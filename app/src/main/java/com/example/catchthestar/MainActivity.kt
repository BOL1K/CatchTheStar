package com.example.catchthestar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---- Константа URL бэкенда ----
const val API_URL = "https://catchthestar-backend-production.up.railway.app"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GameScreen() }
    }
}

data class FallingObject(
    val id: Int,
    var x: Float,
    var y: Float,
    val speed: Float,
    val isBomb: Boolean
)

data class ScoreEntry(
    val player: String,
    val score: Int
)

// ---- HTTP функции ----
suspend fun postScore(player: String, score: Int) = withContext(Dispatchers.IO) {
    try {
        val url = URL("$API_URL/scores")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        val body = JSONObject().apply {
            put("player", player)
            put("score", score)
        }.toString()
        OutputStreamWriter(conn.outputStream).use { it.write(body) }
        conn.responseCode
    } catch (e: Exception) {
        e.printStackTrace()
    }
}

suspend fun getScores(): List<ScoreEntry> = withContext(Dispatchers.IO) {
    try {
        val url = URL("$API_URL/scores")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 5000
        conn.readTimeout = 5000
        val response = conn.inputStream.bufferedReader().readText()
        val arr = JSONArray(response)
        List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            ScoreEntry(obj.getString("player"), obj.getInt("score"))
        }
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()
    }
}

// ---- Экраны ----
enum class Screen { GAME, ENTER_NAME, LEADERBOARD }

@Composable
fun GameScreen() {
    var currentScreen by remember { mutableStateOf(Screen.GAME) }
    var finalScore by remember { mutableIntStateOf(0) }

    when (currentScreen) {
        Screen.GAME -> GamePlay(
            onGameOver = { score ->
                finalScore = score
                currentScreen = Screen.ENTER_NAME
            }
        )
        Screen.ENTER_NAME -> EnterNameScreen(
            score = finalScore,
            onSubmit = { currentScreen = Screen.LEADERBOARD },
            onSkip = { currentScreen = Screen.LEADERBOARD }
        )
        Screen.LEADERBOARD -> LeaderboardScreen(
            onPlayAgain = { currentScreen = Screen.GAME }
        )
    }
}

@Composable
fun GamePlay(onGameOver: (Int) -> Unit) {
    var playerX by remember { mutableFloatStateOf(500f) }
    val playerY = remember { mutableFloatStateOf(1800f) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var gameOver by remember { mutableStateOf(false) }
    var objects by remember { mutableStateOf(listOf<FallingObject>()) }
    var nextId by remember { mutableIntStateOf(0) }
    var screenWidth by remember { mutableFloatStateOf(1080f) }
    var screenHeight by remember { mutableFloatStateOf(1920f) }

    LaunchedEffect(gameOver) {
        if (gameOver) {
            onGameOver(score)
            return@LaunchedEffect
        }
        var spawnTimer = 0
        while (!gameOver) {
            delay(16L)
            spawnTimer++
            if (spawnTimer > 35) {
                spawnTimer = 0
                val isBomb = Random.nextFloat() < 0.25f
                objects = objects + FallingObject(
                    id = nextId++,
                    x = Random.nextFloat() * (screenWidth - 80f) + 40f,
                    y = -50f,
                    speed = 8f + Random.nextFloat() * 6f + score * 0.05f,
                    isBomb = isBomb
                )
            }
            val newObjects = mutableListOf<FallingObject>()
            for (obj in objects) {
                val newY = obj.y + obj.speed
                val dx = obj.x - playerX
                val dy = newY - playerY.value
                val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                when {
                    distance < 90f -> {
                        if (obj.isBomb) {
                            lives--
                            if (lives <= 0) gameOver = true
                        } else {
                            score++
                        }
                    }
                    newY > screenHeight + 50 -> { }
                    else -> newObjects.add(obj.copy(y = newY))
                }
            }
            objects = newObjects
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A2E))
            .pointerInput(gameOver) {
                if (!gameOver) {
                    detectDragGestures { change, _ ->
                        playerX = change.position.x.coerceIn(80f, screenWidth - 80f)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            screenWidth = size.width
            screenHeight = size.height
            playerY.value = size.height - 200f
            for (i in 0..40) {
                val sx = (i * 137 % size.width.toInt()).toFloat()
                val sy = (i * 241 % size.height.toInt()).toFloat()
                drawCircle(color = Color.White.copy(alpha = 0.3f), radius = 2f, center = Offset(sx, sy))
            }
            for (obj in objects) {
                if (obj.isBomb) {
                    drawCircle(color = Color(0xFFFF3355), radius = 45f, center = Offset(obj.x, obj.y))
                    drawCircle(color = Color(0xFFFFAA00), radius = 10f, center = Offset(obj.x + 20f, obj.y - 35f))
                } else {
                    drawStar(obj.x, obj.y, 45f, Color(0xFFFFD700))
                }
            }
            drawCircle(color = Color(0xFF00E5FF), radius = 70f, center = Offset(playerX, playerY.value))
            drawCircle(color = Color(0xFF0A0A2E), radius = 60f, center = Offset(playerX, playerY.value - 20f))
        }

        Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
            Text("Счёт: $score", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Жизни: ${"❤️".repeat(lives.coerceAtLeast(0))}", color = Color.White, fontSize = 22.sp)
        }

        if (score == 0 && !gameOver) {
            Text(
                text = "Двигай палец, чтобы ловить звёзды!\nИзбегай бомб 💣",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center).padding(32.dp)
            )
        }
    }
}

@Composable
fun EnterNameScreen(score: Int, onSubmit: () -> Unit, onSkip: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A2E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Text("Игра окончена", color = Color(0xFFFF3355), fontSize = 42.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Твой счёт: $score", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(32.dp))
            Text("Введи своё имя для таблицы рекордов:", color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                placeholder = { Text("Имя...", color = Color.White.copy(alpha = 0.4f)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF00E5FF),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
                )
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (name.isNotBlank() && !isSaving) {
                        isSaving = true
                        scope.launch {
                            postScore(name.trim(), score)
                            onSubmit()
                        }
                    }
                },
                enabled = name.isNotBlank() && !isSaving,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
            ) {
                Text(if (isSaving) "Сохраняем..." else "Сохранить рекорд", fontSize = 18.sp, color = Color.Black)
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onSkip) {
                Text("Пропустить", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun LeaderboardScreen(onPlayAgain: () -> Unit) {
    var scores by remember { mutableStateOf<List<ScoreEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        scores = getScores()
        isLoading = false
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF0A0A2E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize().padding(24.dp)
        ) {
            Spacer(Modifier.height(48.dp))
            Text("🏆 Таблица рекордов", color = Color(0xFFFFD700), fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(24.dp))

            if (isLoading) {
                CircularProgressIndicator(color = Color(0xFF00E5FF))
            } else if (scores.isEmpty()) {
                Text("Рекордов пока нет!", color = Color.White.copy(alpha = 0.6f), fontSize = 18.sp)
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    itemsIndexed(scores) { index, entry ->
                        val medal = when (index) {
                            0 -> "🥇"
                            1 -> "🥈"
                            2 -> "🥉"
                            else -> "${index + 1}."
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp, horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$medal  ${entry.player}", color = Color.White, fontSize = 20.sp)
                            Text("${entry.score} ⭐", color = Color(0xFFFFD700), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Divider(color = Color.White.copy(alpha = 0.1f))
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF))
            ) {
                Text("Играть снова", fontSize = 20.sp, color = Color.Black)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStar(
    cx: Float, cy: Float, radius: Float, color: Color
) {
    val path = Path()
    val outerR = radius
    val innerR = radius * 0.4f
    for (i in 0..9) {
        val r = if (i % 2 == 0) outerR else innerR
        val angle = Math.PI / 2 + i * Math.PI / 5
        val x = cx + r * cos(angle).toFloat()
        val y = cy - r * sin(angle).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color)
}
