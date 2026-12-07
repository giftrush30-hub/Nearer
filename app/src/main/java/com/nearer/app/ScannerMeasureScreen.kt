package com.nearer.app
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ScannerMeasureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var referenceLength by remember { mutableStateOf("10") }
    var referencePixels by remember { mutableStateOf("200") }
    var targetPixels by remember { mutableStateOf("350") }
    var unit by remember { mutableStateOf("cm") }
    var result by remember { mutableStateOf<ScannerReferenceMeasurement?>(null) }
    var message by remember { mutableStateOf("Measure both widths in the same photo, on the same flat surface.") }
    Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MEASURE FROM A PHOTO", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("Guess an object's size from a photo", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("Use an object whose size you know as a guide. Measure how wide it looks in the photo, then measure the object you want to check. Both objects must be the same distance from the camera.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(referenceLength, { referenceLength = it; result = null }, label = { Text("Size of the guide object ($unit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(referencePixels, { referencePixels = it; result = null }, label = { Text("Guide object's width in the photo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(targetPixels, { targetPixels = it; result = null }, label = { Text("Other object's width in the photo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Button(onClick = { unit = when (unit) { "mm" -> "cm"; "cm" -> "m"; "m" -> "in"; else -> "mm" }; result = null }, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)) { Text("UNIT: $unit · CHANGE") }
                Button(onClick = {
                    result = ScannerReferenceMeasure.estimate(referenceLength.toDoubleOrNull() ?: Double.NaN, referencePixels.toDoubleOrNull() ?: Double.NaN, targetPixels.toDoubleOrNull() ?: Double.NaN, unit)
                    message = if (result == null) "Please enter three positive numbers and try again." else "Estimate worked out using your guide object."
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("GET ESTIMATE") }
                result?.let {
                    Text("Estimated width: %.2f %s".format(it.estimatedLength, it.unit), color = NeaRerPalette.Gold, fontSize = 20.sp)
                    ScannerHistoryStore.record(context, "space", "Photo size estimate", "%.2f %s · reference ratio".format(it.estimatedLength, it.unit))
                }
                Text(message, color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
            }
        }
        Text("This is only a rough guess, not an exact measurement. The camera angle, curved shapes or wrong counts can make the answer very different from the real size.", color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO CHECKS") }
    }
}
