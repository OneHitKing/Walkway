package com.example.walkway

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    StepTrackerScreen()
                }
            }
        }
    }
}

@Composable
private fun StepTrackerScreen() {
    val context = LocalContext.current
    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val stepSensor = remember { sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) }

    val sensorSteps = remember { mutableIntStateOf(0) }
    var simulatedSteps by remember { mutableIntStateOf(0) }
    var baseline by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(stepSensor) {
        if (stepSensor == null) {
            onDispose {}
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val total = event.values.firstOrNull() ?: return
                    val base = baseline ?: total.also { baseline = it }
                    val delta = (total - base).roundToInt().coerceAtLeast(0)
                    sensorSteps.intValue = delta
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    val stepsToday = if (stepSensor == null) simulatedSteps else sensorSteps.intValue
    val distanceKm = stepsToday * STRIDE_LENGTH_METERS / 1000

    val weeklySteps = remember(stepsToday) { buildWeekData(stepsToday) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "Walkway",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        SummaryCard(stepsToday = stepsToday, distanceKm = distanceKm)

        if (stepSensor == null) {
            DemoControls(steps = simulatedSteps, onAddSteps = { simulatedSteps += 500 })
        } else {
            Text(
                text = "Live step counter is active.",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = "Last 7 days",
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )

        StepsGraph(data = weeklySteps)
    }
}

@Composable
private fun SummaryCard(stepsToday: Int, distanceKm: Double) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 2.dp,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "Today", fontSize = 16.sp)
                Text(
                    text = String.format("%,d steps", stepsToday),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format("%.2f km", distanceKm),
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "👣",
                    fontSize = 28.sp
                )
            }
        }
    }
}

@Composable
private fun DemoControls(steps: Int, onAddSteps: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Step sensor not available. Use demo mode.",
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Button(
                onClick = onAddSteps,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text(text = "Add 500 steps (current: $steps)")
            }
        }
    }
}

private data class DaySteps(val label: String, val steps: Int)

private fun buildWeekData(todaySteps: Int): List<DaySteps> {
    val today = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("EEE")
    val baseline = listOf(4200, 6100, 5200, 7800, 6900, 5400, 6000)

    return (0..6).map { index ->
        val date = today.minusDays((6 - index).toLong())
        val steps = if (index == 6) todaySteps else baseline[index]
        DaySteps(label = date.format(formatter), steps = steps)
    }
}

@Composable
private fun StepsGraph(data: List<DaySteps>) {
    val maxSteps = max(data.maxOf { it.steps }, 1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Canvas(modifier = Modifier.height(160.dp).fillMaxWidth()) {
            val xGap = size.width / (data.size - 1)
            val chartHeight = size.height - 16.dp.toPx()

            val path = Path()
            data.forEachIndexed { index, day ->
                val x = xGap * index
                val y = chartHeight - (day.steps / maxSteps.toFloat()) * chartHeight
                if (index == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }

                drawCircle(
                    color = MaterialTheme.colorScheme.primary,
                    radius = 6.dp.toPx(),
                    center = Offset(x, y)
                )
            }

            drawPath(
                path = path,
                color = MaterialTheme.colorScheme.primary,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            data.forEach { day ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = day.label,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = String.format("%,d", day.steps),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private const val STRIDE_LENGTH_METERS = 0.762
