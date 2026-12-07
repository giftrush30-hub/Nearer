package com.nearer.app
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sqrt

@Composable
internal fun ScannerMotionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val samples = remember { mutableStateListOf<Float>() }
    val scope = rememberCoroutineScope()
    var collecting by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf<ScannerMotionReading?>(null) }
    var samplingJob by remember { mutableStateOf<Job?>(null) }
    var status by remember { mutableStateOf("Place the phone securely in your hand. This reads phone movement only.") }
    val listener = remember {
        object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(event: SensorEvent) {
                if (collecting && event.values.size >= 3 && samples.size < 1200) {
                    val magnitude = sqrt(event.values[0] * event.values[0] + event.values[1] * event.values[1] + event.values[2] * event.values[2])
                    samples.add(kotlin.math.abs(magnitude - SensorManager.GRAVITY_EARTH))
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { samplingJob?.cancel(); manager.unregisterListener(listener) } }
    Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Text("MOVEMENT SCANNER", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("Notice how your phone moves", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("This short test measures movement picked up by your phone's motion sensor. Keep the phone in the same position and move gently. It does not assess your health, walking ability or balance.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(status, color = NeaRerPalette.TextPrimary, fontSize = 13.sp)
                reading?.let {
                    Text(it.movementLevel, color = NeaRerPalette.Gold, fontSize = 19.sp)
                    Text("Movement variation: %.2f m/s²".format(it.movementVariation), color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                    Text("Peak variation: %.2f m/s²".format(it.peakVariation), color = NeaRerPalette.TextPrimary, fontSize = 14.sp)
                    Text("${it.sampleCount} sensor samples over ${it.durationSeconds} seconds", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
                }
                Text("A reading depends on how you hold and move the phone. It is not a clinical measurement.", color = NeaRerPalette.TextMuted, fontSize = 11.sp)
            }
        }
        Button(onClick = {
            if (sensor == null) status = "This phone does not report an accelerometer. This tool is unavailable on this device."
            else if (!collecting) {
                samples.clear(); reading = null; collecting = true
                status = "Measuring for 10 seconds. Move the phone gently…"
                if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)) {
                    collecting = false; status = "The motion sensor could not be started on this phone."
                } else samplingJob = scope.launch {
                    delay(10_000)
                    manager.unregisterListener(listener)
                    collecting = false
                    samplingJob = null
                    val result = ScannerMotionAnalyzer.analyze(samples.toList(), 10)
                    reading = result
                    status = if (result == null) "Not enough sensor readings were collected. Please try again." else "Movement reading complete. Nothing was uploaded."
                    result?.let { ScannerHistoryStore.record(context, "interaction", "Movement reading", "${it.movementLevel} · %.2f m/s²".format(it.movementVariation), measurementValue = it.movementVariation.toDouble(), measurementUnit = "m/s²", quality = "${it.sampleCount} motion samples", limitation = "Describes phone movement only; not a balance, gait or health assessment") }
                }
            }
        }, enabled = !collecting, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) {
            Text(if (collecting) "MEASURING…" else "TAKE A 10-SECOND READING")
        }
        if (collecting) Button(onClick = { samplingJob?.cancel(); samplingJob = null; manager.unregisterListener(listener); collecting = false; status = "Reading stopped. Start again when you are ready." }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("STOP READING") }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO SCANNERS") }
    }
}
