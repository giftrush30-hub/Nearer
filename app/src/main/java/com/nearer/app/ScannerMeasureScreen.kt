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
    var message by remember { mutableStateOf("Enter the reference size and both pixel widths to calculate a rough estimate.") }
    Column(Modifier.fillMaxSize().background(NeaRerPalette.Midnight).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MEASURE FROM A PHOTO", color = NeaRerPalette.Gold, fontSize = 11.sp)
        Text("Reference size calculator", color = NeaRerPalette.TextPrimary, fontSize = 24.sp)
        Text("This calculator does not measure a photo automatically yet. First, use an image tool that shows pixel dimensions to measure the known object and the target object in the same photo. Enter those two pixel widths here. Keep both objects on the same flat plane.", color = NeaRerPalette.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
        Surface(color = NeaRerPalette.Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(referenceLength, { referenceLength = it; result = null }, label = { Text("Size of the guide object ($unit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(referencePixels, { referencePixels = it; result = null }, label = { Text("Guide object's width in the photo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(targetPixels, { targetPixels = it; result = null }, label = { Text("Other object's width in the photo") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                Button(onClick = { unit = when (unit) { "mm" -> "cm"; "cm" -> "m"; "m" -> "in"; else -> "mm" }; result = null }, colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Midnight, contentColor = NeaRerPalette.TextPrimary)) { Text("UNIT: $unit · CHANGE") }
                Button(onClick = {
                    result = ScannerReferenceMeasure.estimate(referenceLength.toDoubleOrNull() ?: Double.NaN, referencePixels.toDoubleOrNull() ?: Double.NaN, targetPixels.toDoubleOrNull() ?: Double.NaN, unit)
                    message = if (result == null) "Please enter three positive numbers and try again." else {
                        val saved = result!!
                        ScannerHistoryStore.record(context, "space", "Photo size estimate", "%.2f %s · reference ratio".format(saved.estimatedLength, saved.unit), measurementValue = saved.estimatedLength, measurementUnit = saved.unit, quality = "Reference-based estimate", limitation = "Perspective, angle and pixel measurement can cause substantial error")
                        "Estimate calculated from your reference."
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Gold, contentColor = NeaRerPalette.Midnight)) { Text("GET ESTIMATE") }
                result?.let {
                    Text("Estimated width: %.2f %s".format(it.estimatedLength, it.unit), color = NeaRerPalette.Gold, fontSize = 20.sp)
                }
                Text(message, color = NeaRerPalette.TextPrimary, fontSize = 12.sp)
            }
        }
        Text("This is only a calculator for manually measured pixel widths. NeaRer does not select the photo or find its edges automatically yet. Camera angle, perspective, curved surfaces and inaccurate pixel counts can cause large errors.", color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeaRerPalette.Panel, contentColor = NeaRerPalette.TextPrimary)) { Text("BACK TO CHECKS") }
    }
}
