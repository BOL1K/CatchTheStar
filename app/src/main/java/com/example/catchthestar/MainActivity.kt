package com.example.catchthestar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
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
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GameScreen()
        }
    }
}

// ---- Игровые объекты ----
data class FallingObject(
    val id: Int,
    var x: Float,
    var y: Float,
    val speed: Float,
    val isBomb: Boolean
)

@Composable
fun GameScreen() {
    var playerX by remember { mutableFloatStateOf(500f) }
    val playerY = remember { mutableFloatStateOf(1800f) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var gameOver by remember { mutableStateOf(false) }
    var objects by remember { mutableStateOf(listOf<FallingObject>()) }
    var nextId by remember { mutableIntStateOf(0) }
    var screenWidth by remember { mutableFloatStateOf(1080f) }
    var screenHeight by remember { mutableFloatStateOf(1920f) }

    // ---- Игровой цикл ----
    LaunchedEffect(gameOver) {
        if (gameOver) return@LaunchedEffect
        var spawnTimer = 0
        while (!gameOver) {
            delay(16L) // ~60 FPS
            spawnTimer++

            // Спавн новых объектов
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

            // Обновление позиций + проверка столкновений
            val newObjects = mutableListOf<FallingObject>()
            for (obj in objects) {
                val newY = obj.y + obj.speed
                val dx = obj.x - playerX
                val dy = newY - playerY.value
                val distance = kotlin.math.sqrt(dx * dx + dy * dy)

                when {
                    distance < 90f -> {
                        // Столкновение с игроком
                        if (obj.isBomb) {
                            lives--
                            if (lives <= 0) gameOver = true
                        } else {
                            score++
                        }
                    }
                    newY > screenHeight + 50 -> {
                        // Упал за экран — пропадает
                    }
                    else -> {
                        newObjects.add(obj.copy(y = newY))
                    }
                }
            }
            objects = newObjects
        }
    }

    // ---- Отрисовка ----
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

            // Звёздное небо (фон)
            for (i in 0..40) {
                val sx = (i * 137 % size.width.toInt()).toFloat()
                val sy = (i * 241 % size.height.toInt()).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.3f),
                    radius = 2f,
                    center = Offset(sx, sy)
                )
            }

            // Падающие объекты
            for (obj in objects) {
                if (obj.isBomb) {
                    // Бомба — красный круг с фитилём
                    drawCircle(
                        color = Color(0xFFFF3355),
                        radius = 45f,
                        center = Offset(obj.x, obj.y)
                    )
                    drawCircle(
                        color = Color(0xFFFFAA00),
                        radius = 10f,
                        center = Offset(obj.x + 20f, obj.y - 35f)
                    )
                } else {
                    // Звезда (5 лучей)
                    drawStar(obj.x, obj.y, 45f, Color(0xFFFFD700))
                }
            }

            // Игрок — корзинка (полукруг)
            drawCircle(
                color = Color(0xFF00E5FF),
                radius = 70f,
                center = Offset(playerX, playerY.value)
            )
            drawCircle(
                color = Color(0xFF0A0A2E),
                radius = 60f,
                center = Offset(playerX, playerY.value - 20f)
            )
        }

        // UI поверх
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
        ) {
            Text(
                text = "Счёт: $score",
                color = Color.White,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Жизни: ${"❤️".repeat(lives.coerceAtLeast(0))}",
                color = Color.White,
                fontSize = 22.sp
            )
        }

        // Экран Game Over
        if (gameOver) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Игра окончена",
                    color = Color(0xFFFF3355),
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Финальный счёт: $score",
                    color = Color.White,
                    fontSize = 26.sp
                )
                Spacer(modifier = Modifier.height(32.dp))
                Button(
                    onClick = {
                        score = 0
                        lives = 3
                        objects = emptyList()
                        gameOver = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF00E5FF)
                    )
                ) {
                    Text("Играть снова", fontSize = 20.sp, color = Color.Black)
                }
            }
        }

        // Подсказка
        if (score == 0 && !gameOver) {
            Text(
                text = "Двигай палец, чтобы ловить звёзды!\nИзбегай бомб 💣",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 18.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(32.dp)
            )
        }
    }
}

// Рисуем 5-конечную звезду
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
