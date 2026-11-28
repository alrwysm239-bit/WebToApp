package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.i18n.LocalStrings
import com.example.ui.theme.accessibleOnColor
import com.example.ui.theme.contrastRatio
import java.util.Locale

@Composable
fun ColorPickerDialog(
    initialColor: Color,
    onDismiss: () -> Unit,
    onColorSelected: (Long) -> Unit,
) {
    val strings = LocalStrings.current
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { AndroidColor.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember {
        mutableStateOf(String.format(Locale.US, "#%06X", 0xFFFFFF and initialColor.toArgb()))
    }

    val currentArgb = remember(hue, sat, value) {
        AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
    }
    val currentColor = Color(currentArgb)
    val onCurrentColor = accessibleOnColor(currentColor)
    val contrastOnSurface = contrastRatio(currentColor, MaterialTheme.colorScheme.surface)
    val contrastOnSwatch = contrastRatio(onCurrentColor, currentColor)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.imePadding(),
        title = { Text(strings.customColorPickerTitle, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = currentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = String.format(Locale.US, "#%06X", 0xFFFFFF and currentArgb),
                            color = onCurrentColor,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "AA ${String.format(Locale.US, "%.1f", contrastOnSwatch)}:1",
                            color = onCurrentColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Text(
                    text = "${strings.wcagContrastLabel}: ${String.format(Locale.US, "%.1f", contrastOnSurface)}:1",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Column {
                    Text(
                        text = "${strings.colorHueLabel} (${hue.toInt()}°)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = hue,
                        onValueChange = {
                            hue = it
                            val rgb = AndroidColor.HSVToColor(floatArrayOf(it, sat, value))
                            hexInput = String.format(Locale.US, "#%06X", 0xFFFFFF and rgb)
                        },
                        valueRange = 0f..360f,
                    )
                }

                Column {
                    Text(
                        text = "${strings.colorSaturationLabel} (${(sat * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = sat,
                        onValueChange = {
                            sat = it
                            val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, it, value))
                            hexInput = String.format(Locale.US, "#%06X", 0xFFFFFF and rgb)
                        },
                        valueRange = 0f..1f,
                    )
                }

                Column {
                    Text(
                        text = "${strings.colorBrightnessLabel} (${(value * 100).toInt()}%)",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Slider(
                        value = value,
                        onValueChange = {
                            value = it
                            val rgb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, it))
                            hexInput = String.format(Locale.US, "#%06X", 0xFFFFFF and rgb)
                        },
                        valueRange = 0.15f..1f,
                    )
                }

                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        hexInput = raw
                        val normalized = raw.trim().let { if (it.startsWith("#")) it else "#$it" }
                        if (normalized.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
                            val parsed = AndroidColor.parseColor(normalized)
                            val hsv = FloatArray(3)
                            AndroidColor.colorToHSV(parsed, hsv)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                        }
                    },
                    label = { Text(strings.colorHexLabel) },
                    singleLine = true,
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(currentColor)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_color_hex_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onColorSelected(currentArgb.toLong() and 0xFFFFFFFFL) },
                modifier = Modifier.testTag("apply_custom_color_btn"),
            ) {
                Text(strings.applyAction)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        },
    )
}
