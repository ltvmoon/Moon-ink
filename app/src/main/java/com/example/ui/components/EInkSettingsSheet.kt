package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.drive.LocalGoogleDriveSyncViewModel
import com.example.eink.AmbientLightState
import com.example.eink.EInkSettings
import com.example.quotes.LocalQuoteUiState
import com.example.ui.theme.EInkPaperTone
import com.example.ui.theme.LocalEInkTone
import com.example.ui.theme.ReaderFontChoice
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EInkSettingsSheet(
    settings: EInkSettings,
    ambientLight: AmbientLightState,
    showReaderControls: Boolean = true,
    onUpdate: ((EInkSettings) -> EInkSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val baseTypography = MaterialTheme.typography
    val sheetTypography = if (showReaderControls) {
        baseTypography.copy(
            titleLarge = baseTypography.titleLarge.scaledBy(1.28f),
            titleMedium = baseTypography.titleMedium.scaledBy(1.28f),
            titleSmall = baseTypography.titleSmall.scaledBy(1.28f),
            bodyLarge = baseTypography.bodyLarge.scaledBy(1.28f),
            bodyMedium = baseTypography.bodyMedium.scaledBy(1.28f),
            bodySmall = baseTypography.bodySmall.scaledBy(1.28f),
            labelLarge = baseTypography.labelLarge.scaledBy(1.28f),
            labelMedium = baseTypography.labelMedium.scaledBy(1.28f),
            labelSmall = baseTypography.labelSmall.scaledBy(1.28f)
        )
    } else {
        baseTypography
    }
    val sheetMaxHeight = if (showReaderControls) 720.dp else 580.dp
    val brandIconSize = if (showReaderControls) 42.dp else 32.dp
    val closeBtnSize = if (showReaderControls) 58.dp else 48.dp
    val closeIconSize = if (showReaderControls) 32.dp else 24.dp

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tone.paperBase,
        contentColor = tone.inkPrimary,
        scrimColor = tone.inkPrimary.copy(alpha = 0.25f)
    ) {
        MaterialTheme(
            colorScheme = MaterialTheme.colorScheme,
            typography = sheetTypography,
            shapes = MaterialTheme.shapes
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = sheetMaxHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = if (showReaderControls) 22.dp else 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(if (showReaderControls) 16.dp else 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_moon_ink_brand),
                            contentDescription = "Biểu tượng Moon-Ink",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(brandIconSize)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "Quang học & Đọc sách",
                            style = MaterialTheme.typography.titleLarge,
                            color = tone.inkPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(closeBtnSize)
                            .testTag("close_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Đóng cài đặt",
                            tint = tone.inkPrimary,
                            modifier = Modifier.size(closeIconSize)
                        )
                    }
                }

                HorizontalDivider(color = tone.hairline)

            // 1. Paper Tone Palette
            SectionTitle("Bảng màu giấy E-Ink")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EInkPaperTone.entries.forEach { option ->
                    val selected = settings.paperTone == option
                    Surface(
                        modifier = Modifier
                            .testTag("tone_${option.id}")
                            .clickable { onUpdate { it.copy(paperTone = option) } },
                        shape = RoundedCornerShape(6.dp),
                        color = option.paperBase,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) tone.inkPrimary else tone.hairline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Aa",
                                style = MaterialTheme.typography.titleMedium,
                                color = option.inkPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = option.inkSecondary
                            )
                        }
                    }
                }
            }

            // 2. Ambient Light & Manual Brightness
            SectionTitle("Ánh sáng & Bộ lọc xanh")
            SettingSwitchRow(
                label = "Cảm biến ánh sáng tự động",
                subtitle = if (ambientLight.sensorAvailable) {
                    "Đang đo: ${ambientLight.smoothedLux.roundToInt()} lux"
                } else {
                    "Thiết bị không có cảm biến TYPE_LIGHT"
                },
                checked = settings.ambientMatchingEnabled,
                testTag = "switch_ambient_matching",
                onCheckedChange = { checked -> onUpdate { it.copy(ambientMatchingEnabled = checked) } }
            )

            if (!settings.ambientMatchingEnabled) {
                SettingSliderRow(
                    label = "Độ sáng hiển thị",
                    valueText = "${(settings.manualBrightness * 100).roundToInt()}%",
                    value = settings.manualBrightness,
                    valueRange = 0.05f..1.0f,
                    testTag = "slider_manual_brightness",
                    onValueChange = { v -> onUpdate { it.copy(manualBrightness = v) } }
                )
            }

            SettingSliderRow(
                label = "Bộ lọc ánh sáng xanh (ấm)",
                valueText = "${(settings.blueLightFilter * 100).roundToInt()}%",
                value = settings.blueLightFilter,
                valueRange = 0f..1.0f,
                testTag = "slider_blue_light",
                onValueChange = { v -> onUpdate { it.copy(blueLightFilter = v) } }
            )

            SettingSliderRow(
                label = "Hạt vân giấy tĩnh",
                valueText = "${(settings.grainStrength * 100).roundToInt()}%",
                value = settings.grainStrength,
                valueRange = 0f..0.12f,
                testTag = "slider_grain_strength",
                onValueChange = { v -> onUpdate { it.copy(grainStrength = v) } }
            )

            SettingSwitchRow(
                label = "AGSL Shader 16 mức xám",
                subtitle = "Áp dụng đồng nhất lên toàn bộ 3 màn hình",
                checked = settings.shaderEnabled,
                testTag = "switch_shader_enabled",
                onCheckedChange = { checked -> onUpdate { it.copy(shaderEnabled = checked) } }
            )

            SettingSwitchRow(
                label = "Bayer 4×4 Dithering",
                subtitle = "Chống bệt màu trên ảnh bìa và minh họa",
                checked = settings.ditheringEnabled,
                testTag = "switch_dithering",
                onCheckedChange = { checked -> onUpdate { it.copy(ditheringEnabled = checked) } }
            )

            HorizontalDivider(color = tone.hairline)

            // 3. Refresh & Ghosting
            SectionTitle("Hành vi làm tươi E-Ink")
            SettingSliderRow(
                label = "Chu kỳ Full Refresh Flash",
                valueText = "${settings.fullRefreshInterval} trang",
                value = settings.fullRefreshInterval.toFloat(),
                valueRange = 1f..20f,
                steps = 18,
                testTag = "slider_refresh_interval",
                onValueChange = { v -> onUpdate { it.copy(fullRefreshInterval = v.roundToInt()) } }
            )
            SettingSliderRow(
                label = "Độ dài chớp làm tươi",
                valueText = "${settings.refreshFlashMs} ms",
                value = settings.refreshFlashMs.toFloat(),
                valueRange = 40f..80f,
                steps = 7,
                testTag = "slider_refresh_flash_ms",
                onValueChange = { v -> onUpdate { it.copy(refreshFlashMs = v.roundToInt()) } }
            )
            SettingSwitchRow(
                label = "Hiệu ứng lưu ảnh (Ghosting)",
                subtitle = "Mờ siêu nhẹ trang trước, xóa khi Full Refresh",
                checked = settings.ghostingEnabled,
                testTag = "switch_ghosting",
                onCheckedChange = { checked -> onUpdate { it.copy(ghostingEnabled = checked) } }
            )

            val driveViewModel = LocalGoogleDriveSyncViewModel.current
            if (driveViewModel != null) {
                HorizontalDivider(color = tone.hairline)
                GoogleDriveSyncSection(viewModel = driveViewModel)
            }

            val quoteUiState = LocalQuoteUiState.current
            HorizontalDivider(color = tone.hairline)
            QuoteSettingsSection(
                settings = settings,
                onUpdate = onUpdate,
                onSendTestNotification = { quoteUiState?.onSendTestNotification?.invoke() }
            )

            if (showReaderControls) {
                HorizontalDivider(color = tone.hairline)
                SectionTitle("Chữ & Bố cục trang")

                // Font selector chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReaderFontChoice.entries.forEach { font ->
                        val selected = settings.fontChoice == font
                        Surface(
                            modifier = Modifier
                                .testTag("font_${font.id}")
                                .clickable { onUpdate { it.copy(fontChoice = font) } },
                            shape = RoundedCornerShape(4.dp),
                            color = if (selected) tone.inkPrimary else tone.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
                        ) {
                            Text(
                                text = font.label,
                                fontFamily = font.fontFamily,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) tone.paperBase else tone.inkPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }

                SettingSliderRow(
                    label = "Cỡ chữ",
                    valueText = "${settings.fontSizeSp.roundToInt()} sp",
                    value = settings.fontSizeSp,
                    valueRange = 13f..30f,
                    testTag = "slider_font_size",
                    onValueChange = { v -> onUpdate { it.copy(fontSizeSp = v) } }
                )
                SettingSliderRow(
                    label = "Độ đậm quang học (Gamma)",
                    valueText = "Mức ${settings.opticalBoldness}",
                    value = settings.opticalBoldness.toFloat(),
                    valueRange = 0f..4f,
                    steps = 3,
                    testTag = "slider_optical_boldness",
                    onValueChange = { v -> onUpdate { it.copy(opticalBoldness = v.roundToInt()) } }
                )
                SettingSliderRow(
                    label = "Giãn dòng",
                    valueText = String.format("%.2f×", settings.lineHeightMult),
                    value = settings.lineHeightMult,
                    valueRange = 1.2f..2.0f,
                    testTag = "slider_line_height",
                    onValueChange = { v -> onUpdate { it.copy(lineHeightMult = v) } }
                )
                SettingSliderRow(
                    label = "Lề trang",
                    valueText = "${settings.marginDp} dp",
                    value = settings.marginDp.toFloat(),
                    valueRange = 12f..40f,
                    testTag = "slider_margin",
                    onValueChange = { v -> onUpdate { it.copy(marginDp = v.roundToInt()) } }
                )
                SettingSwitchRow(
                    label = "Căn đều hai bên (Justify)",
                    checked = settings.justifyText,
                    testTag = "switch_justify",
                    onCheckedChange = { checked -> onUpdate { it.copy(justifyText = checked) } }
                )
                SettingSwitchRow(
                    label = "Lật trang bằng phím âm lượng",
                    checked = settings.volumeKeyTurn,
                    testTag = "switch_volume_key",
                    onCheckedChange = { checked -> onUpdate { it.copy(volumeKeyTurn = checked) } }
                )
                SettingSwitchRow(
                    label = "Toàn màn hình kiểu Kindle",
                    subtitle = "Ẩn thanh trạng thái và điều hướng hệ thống",
                    checked = settings.immersiveReaderMode,
                    testTag = "switch_immersive",
                    onCheckedChange = { checked -> onUpdate { it.copy(immersiveReaderMode = checked) } }
                )
                SettingSwitchRow(
                    label = "Nhắc nghỉ mắt 20-20-20",
                    subtitle = "Khung chữ tĩnh mỗi 20 phút, đếm ngược 20 giây",
                    checked = settings.eyeRest202020,
                    testTag = "switch_eye_rest",
                    onCheckedChange = { checked -> onUpdate { it.copy(eyeRest202020 = checked) } }
                )
                SettingSwitchRow(
                    label = "Cắt lề trắng PDF tự động",
                    subtitle = "Tự động mở rộng vùng chữ PDF 20–35%",
                    checked = settings.pdfAutoCrop,
                    testTag = "switch_pdf_crop",
                    onCheckedChange = { checked -> onUpdate { it.copy(pdfAutoCrop = checked) } }
                )
            }
        }
        }
    }
}

private fun TextStyle.scaledBy(factor: Float): TextStyle {
    return copy(
        fontSize = if (fontSize.isSpecified) fontSize * factor else fontSize,
        lineHeight = if (lineHeight.isSpecified) lineHeight * factor else lineHeight
    )
}

@Composable
private fun SectionTitle(title: String) {
    val tone = LocalEInkTone.current
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = tone.inkSecondary,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun SettingSwitchRow(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val tone = LocalEInkTone.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = tone.inkPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = tone.inkSecondary)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = tone.paperBase,
                checkedTrackColor = tone.inkPrimary,
                uncheckedThumbColor = tone.inkSecondary,
                uncheckedTrackColor = tone.surfaceElevated,
                uncheckedBorderColor = tone.hairline
            )
        )
    }
}

@Composable
private fun SettingSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val tone = LocalEInkTone.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = tone.inkPrimary)
            Text(text = valueText, style = MaterialTheme.typography.labelLarge, color = tone.inkSecondary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = tone.inkPrimary,
                activeTrackColor = tone.inkPrimary,
                inactiveTrackColor = tone.hairline
            )
        )
    }
}
