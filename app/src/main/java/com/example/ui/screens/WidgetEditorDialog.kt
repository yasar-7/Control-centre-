package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.InstalledAppInfo
import com.example.model.SonicConfigCodec
import com.example.model.SonicWidgetConfig
import com.example.model.SonicWidgetType
import com.example.model.WidgetShape
import com.example.ui.components.SonicIconMapper
import com.example.ui.theme.SonicFontOption
import kotlin.math.roundToInt

private val WIDGET_BG_PALETTE = listOf("#142038", "#0B0E14", "#1F2937", "#1B2E4B", "#261B3E", "#FFFFFF")
private val WIDGET_ACCENT_PALETTE = listOf("#00E5FF", "#2979FF", "#00E676", "#FFB300", "#FF5252", "#7C4DFF")

@Composable
fun WidgetEditorDialog(
    widget: SonicWidgetConfig,
    installedApps: List<InstalledAppInfo>,
    onDismiss: () -> Unit,
    onSave: (SonicWidgetConfig) -> Unit,
    onSavePreset: (SonicWidgetConfig, String) -> Unit
) {
    var title by remember { mutableStateOf(widget.title) }
    var colSpan by remember { mutableIntStateOf(widget.colSpan) }
    var heightDp by remember { mutableIntStateOf(widget.heightDp) }
    var bgHex by remember { mutableStateOf(widget.bgColorHex) }
    var accentHex by remember { mutableStateOf(widget.accentColorHex) }
    var alpha by remember { mutableFloatStateOf(widget.alpha) }
    var cornerRadius by remember { mutableIntStateOf(widget.cornerRadiusDp) }
    var fontId by remember { mutableStateOf(widget.fontId) }
    var textSizeSp by remember { mutableIntStateOf(widget.textSizeSp) }
    var spacingDp by remember { mutableIntStateOf(widget.spacingDp) }
    var shape by remember { mutableStateOf(widget.shape) }
    var iconKey by remember { mutableStateOf(widget.iconKey) }
    var shortcutPkg by remember { mutableStateOf(widget.shortcutPackage) }
    var shortcutUrl by remember { mutableStateOf(widget.shortcutUrl) }
    var presetName by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${widget.type.label}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Widget Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Width Span", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = colSpan == 1, onClick = { colSpan = 1 }, label = { Text("1 Column") })
                    FilterChip(selected = colSpan == 2, onClick = { colSpan = 2 }, label = { Text("2 Columns (Full)") })
                }

                Text("Height: ${heightDp}dp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = heightDp.toFloat(),
                    onValueChange = { heightDp = it.roundToInt() },
                    valueRange = 96f..240f
                )

                Text("Shape", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WidgetShape.entries.forEach { ws ->
                        FilterChip(selected = shape == ws, onClick = { shape = ws }, label = { Text(ws.label) })
                    }
                }

                Text("Corner Radius: ${cornerRadius}dp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = cornerRadius.toFloat(),
                    onValueChange = { cornerRadius = it.roundToInt() },
                    valueRange = 4f..36f
                )

                Text("Transparency: ${(alpha * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = alpha,
                    onValueChange = { alpha = it },
                    valueRange = 0.25f..1.0f
                )

                Text("Text Size: ${textSizeSp}sp • Spacing: ${spacingDp}dp", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = textSizeSp.toFloat(),
                    onValueChange = { textSizeSp = it.roundToInt() },
                    valueRange = 12f..26f
                )
                Slider(
                    value = spacingDp.toFloat(),
                    onValueChange = { spacingDp = it.roundToInt() },
                    valueRange = 6f..22f
                )

                Text("Font Family", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SonicFontOption.entries.forEach { f ->
                        FilterChip(selected = fontId == f.id, onClick = { fontId = f.id }, label = { Text(f.label) })
                    }
                }

                Text("Background Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WIDGET_BG_PALETTE.forEach { hex ->
                        val c = SonicIconMapper.parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (bgHex == hex) 2.5.dp else 1.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable { bgHex = hex }
                        )
                    }
                }

                Text("Accent Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WIDGET_ACCENT_PALETTE.forEach { hex ->
                        val c = SonicIconMapper.parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (accentHex == hex) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .clickable { accentHex = hex }
                        )
                    }
                }

                Text("Icon", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SonicIconMapper.allIconKeys.forEach { key ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key },
                            label = {
                                Icon(
                                    imageVector = SonicIconMapper.iconFor(key),
                                    contentDescription = key,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                if (widget.type == SonicWidgetType.APP_SHORTCUT || widget.type == SonicWidgetType.CUSTOM_TILE) {
                    OutlinedTextField(
                        value = shortcutUrl,
                        onValueChange = { shortcutUrl = it },
                        label = { Text("Website URL (optional, https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Or App Package:", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        installedApps.take(15).forEach { app ->
                            FilterChip(
                                selected = shortcutPkg == app.packageName,
                                onClick = { shortcutPkg = app.packageName },
                                label = { Text(app.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name (optional to save preset)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val updated = buildConfig(
                            widget, title, colSpan, heightDp, bgHex, accentHex, alpha,
                            cornerRadius, fontId, textSizeSp, spacingDp, shape, iconKey,
                            shortcutPkg, shortcutUrl
                        )
                        onSavePreset(updated, presetName)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save as Reusable Widget Preset")
                }

                errorText?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (!SonicConfigCodec.isSafeUrl(shortcutUrl)) {
                    errorText = "Shortcut URL must start with http:// or https://"
                    return@Button
                }
                onSave(
                    buildConfig(
                        widget, title, colSpan, heightDp, bgHex, accentHex, alpha,
                        cornerRadius, fontId, textSizeSp, spacingDp, shape, iconKey,
                        shortcutPkg, shortcutUrl
                    )
                )
            }) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun buildConfig(
    base: SonicWidgetConfig,
    title: String,
    colSpan: Int,
    heightDp: Int,
    bgHex: String,
    accentHex: String,
    alpha: Float,
    cornerRadius: Int,
    fontId: String,
    textSizeSp: Int,
    spacingDp: Int,
    shape: WidgetShape,
    iconKey: String,
    shortcutPkg: String,
    shortcutUrl: String
): SonicWidgetConfig = base.copy(
    title = title.trim().ifEmpty { base.type.label }.take(28),
    colSpan = colSpan,
    heightDp = heightDp,
    bgColorHex = bgHex,
    accentColorHex = accentHex,
    alpha = alpha,
    cornerRadiusDp = cornerRadius,
    fontId = fontId,
    textSizeSp = textSizeSp,
    spacingDp = spacingDp,
    shape = shape,
    iconKey = iconKey,
    shortcutPackage = shortcutPkg.trim(),
    shortcutUrl = shortcutUrl.trim()
)
