package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.ScatterPlot
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.eink.AmbientLightState
import com.example.eink.EInkSettings
import com.example.eink.eInkOpticalSurface
import com.example.reader.MonthlyReadingStats
import com.example.stats.PetLifecycleEngine
import com.example.stats.PetSpecies
import com.example.stats.PixelPetCanvas
import com.example.ui.StatsChartMode
import com.example.ui.StatsUiState
import com.example.ui.components.EInkSettingsSheet
import com.example.ui.theme.LocalEInkTone
import java.util.Locale

@Composable
fun StatsScreen(
    uiState: StatsUiState,
    settings: EInkSettings,
    ambientLight: AmbientLightState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleChartMode: () -> Unit,
    onSetAdoptDialogVisible: (Boolean) -> Unit,
    onAdoptSpecies: (PetSpecies) -> Unit,
    onUpdateSettings: ((EInkSettings) -> EInkSettings) -> Unit,
    onBack: () -> Unit
) {
    val tone = LocalEInkTone.current
    var showSettingsSheet by remember { mutableStateOf(false) }

    val pet = uiState.activePet
    val species = uiState.species
    val stage = pet?.evolutionStage ?: 0
    val isDead = pet?.isDead == true
    val isMatured = pet?.isMatured == true
    val isResting = uiState.isResting

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .eInkOpticalSurface(settings, ambientLight),
        containerColor = tone.paperBase,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("stats_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại thư viện",
                            tint = tone.inkPrimary
                        )
                    }
                    Text(
                        text = "Linh Thú & Thống Kê",
                        style = MaterialTheme.typography.headlineSmall,
                        color = tone.inkPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("stats_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Cài đặt E-Ink",
                            tint = tone.inkPrimary
                        )
                    }
                }
                HorizontalDivider(color = tone.hairline)
            }

            // 1. Pixel Pet Stage Card
            item(key = "pet_stage") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.inkPrimary)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = species.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = tone.inkPrimary
                                )
                                Text(
                                    text = "${species.subtitle} • Cấp $stage/4",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tone.inkSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = { onSetAdoptDialogVisible(true) },
                                border = BorderStroke(1.dp, tone.inkPrimary),
                                modifier = Modifier.testTag("open_adopt_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Pets,
                                    contentDescription = null,
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDead || isMatured) "Nuôi mới" else "Đổi loài",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = tone.inkPrimary
                                )
                            }
                        }

                        // Monochrome 16x16 pixel enclosure
                        Box(
                            modifier = Modifier
                                .size(176.dp)
                                .background(tone.paperBase)
                                .border(1.dp, tone.hairline)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PixelPetCanvas(
                                species = species,
                                stage = stage,
                                inkColor = tone.inkPrimary,
                                isResting = isResting,
                                isDead = isDead,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Text(
                            text = when {
                                isDead -> "Linh Thú đã qua đời do 48 giờ ngừng đọc"
                                isMatured -> "Trưởng thành hoàn toàn: ${species.stageLabel(4)}"
                                isResting -> {
                                    val h = uiState.remainingCooldownMs / 3_600_000L
                                    val m = (uiState.remainingCooldownMs % 3_600_000L) / 60_000L
                                    "Đang nghỉ ngơi (${h}g ${m}p nữa tiếp tục)"
                                }
                                else -> species.stageLabel(stage)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkPrimary
                        )

                        // Today's 30m minimum / 2h cap tracker
                        val rawMins = ((pet?.dailyRawSeconds ?: 0L) / 60L).toInt()
                        val creditedMins = ((pet?.dailyCreditedSeconds ?: 0L) / 60L).toInt()
                        Text(
                            text = "Hôm nay: $rawMins phút đọc • Tích lũy: $creditedMins / 120 phút (Tối thiểu 30p)",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary
                        )

                        // Evolution progress bar (4 milestones: 5h, 10h, 15h, 20h)
                        val totalHours = (pet?.totalCreditedSeconds ?: 0L) / 3600f
                        val fraction = (totalHours / 20f).coerceIn(0f, 1f)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Tiến hóa: %.1f / 20.0 giờ", totalHours),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tone.inkPrimary
                                )
                                Text(
                                    text = "${(fraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tone.inkSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .background(tone.paperBase)
                                    .border(1.dp, tone.inkSecondary)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(fraction)
                                        .height(10.dp)
                                        .background(tone.inkPrimary)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                listOf("0h", "5h", "10h", "15h", "20h").forEach { mark ->
                                    Text(
                                        text = mark,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tone.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Matured Pets Hall of Fame
            item(key = "matured_pets") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.hairline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Bảng Vàng Trưởng Thành (${uiState.maturedPets.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = tone.inkPrimary
                        )
                        if (uiState.maturedPets.isEmpty()) {
                            Text(
                                text = "Hoàn thành 20 giờ đọc (Cấp 4) để ghi danh Linh Thú đầu tiên.",
                                style = MaterialTheme.typography.bodySmall,
                                color = tone.inkSecondary
                            )
                        } else {
                            uiState.maturedPets.forEach { matured ->
                                val sp = PetSpecies.fromId(matured.speciesId)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.5.dp, tone.hairline)
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PixelPetCanvas(
                                        species = sp,
                                        stage = 4,
                                        inkColor = tone.inkPrimary,
                                        animate = false,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = matured.speciesName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = tone.inkPrimary
                                        )
                                        Text(
                                            text = String.format(Locale.US, "Hoàn thành %.0f giờ đọc", matured.totalHours),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tone.inkSecondary
                                        )
                                    }
                                    Text(
                                        text = "+1",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tone.inkPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Minimalist Reading Statistics + Monthly Chart
            uiState.monthlyStats?.let { stats ->
                item(key = "kpi_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            label = "Chuỗi ngày",
                            value = "${stats.streakDays}",
                            unit = "ngày",
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Giờ / 7 ngày",
                            value = String.format(Locale.US, "%.1f", stats.last7DaysHours),
                            unit = "giờ",
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            label = "Từ / phút",
                            value = "${stats.averageWpm}",
                            unit = "WPM",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "monthly_chart") {
                    MonthlyChartCard(
                        stats = stats,
                        chartMode = uiState.chartMode,
                        onPrevMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        onToggleMode = onToggleChartMode
                    )
                }
            }
        }
    }

    if (uiState.showAdoptDialog) {
        AdoptPetSpeciesDialog(
            currentSpecies = species,
            onSelect = onAdoptSpecies,
            onDismiss = { onSetAdoptDialogVisible(false) }
        )
    }

    if (showSettingsSheet) {
        EInkSettingsSheet(
            settings = settings,
            ambientLight = ambientLight,
            showReaderControls = false,
            onUpdate = onUpdateSettings,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    val tone = LocalEInkTone.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = tone.surfaceElevated,
        border = BorderStroke(1.dp, tone.hairline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = tone.inkPrimary,
                maxLines = 1
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = tone.inkSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tone.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MonthlyChartCard(
    stats: MonthlyReadingStats,
    chartMode: StatsChartMode,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggleMode: () -> Unit
) {
    val tone = LocalEInkTone.current
    val maxSeconds = remember(stats) {
        maxOf(
            stats.goalSecondsPerDay * 2L,
            stats.points.maxOfOrNull { it.secondsRead } ?: 3600L
        ).toFloat()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        color = tone.surfaceElevated,
        border = BorderStroke(1.dp, tone.hairline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("chart_prev_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Tháng trước",
                            tint = tone.inkPrimary
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "Tháng %02d/%d", stats.monthZeroIndexed + 1, stats.year),
                        style = MaterialTheme.typography.titleMedium,
                        color = tone.inkPrimary
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("chart_next_month")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Tháng sau",
                            tint = tone.inkPrimary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onToggleMode,
                    border = BorderStroke(1.dp, tone.hairline),
                    modifier = Modifier.testTag("chart_toggle_mode")
                ) {
                    Icon(
                        imageVector = if (chartMode == StatsChartMode.COLUMN) Icons.Filled.BarChart else Icons.Filled.ScatterPlot,
                        contentDescription = null,
                        tint = tone.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (chartMode == StatsChartMode.COLUMN) "Cột" else "Chấm",
                        style = MaterialTheme.typography.labelMedium,
                        color = tone.inkPrimary
                    )
                }
            }

            // Pure monochrome Canvas chart with dashed 30-minute goal line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .background(tone.paperBase)
                    .border(1.dp, tone.hairline)
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = stats.points.size.coerceAtLeast(1)
                    val stepW = size.width / count
                    val bottomY = size.height

                    // Dashed 30m/day goal line
                    val goalRatio = (stats.goalSecondsPerDay.toFloat() / maxSeconds).coerceIn(0f, 1f)
                    val goalY = bottomY * (1f - goalRatio)
                    drawLine(
                        color = tone.inkSecondary,
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    stats.points.forEachIndexed { idx, point ->
                        val ratio = (point.secondsRead.toFloat() / maxSeconds).coerceIn(0f, 1f)
                        val barH = bottomY * ratio
                        val centerX = idx * stepW + stepW / 2f

                        if (chartMode == StatsChartMode.COLUMN) {
                            val barW = (stepW * 0.56f).coerceAtLeast(2.5f)
                            if (barH > 0f) {
                                drawRect(
                                    color = tone.inkPrimary,
                                    topLeft = Offset(centerX - barW / 2f, bottomY - barH),
                                    size = Size(barW, barH)
                                )
                            } else {
                                drawRect(
                                    color = tone.hairline,
                                    topLeft = Offset(centerX - barW / 2f, bottomY - 2f),
                                    size = Size(barW, 2f)
                                )
                            }
                        } else {
                            val yPos = if (point.secondsRead > 0L) bottomY - barH else bottomY - 4f
                            val radius = if (point.secondsRead > 0L) (stepW * 0.34f).coerceIn(3f, 8f) else 2f
                            drawCircle(
                                color = if (point.secondsRead > 0L) tone.inkPrimary else tone.hairline,
                                radius = radius,
                                center = Offset(centerX, yPos)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1", style = MaterialTheme.typography.labelSmall, color = tone.inkSecondary)
                Text("Nét đứt: mục tiêu 30 phút/ngày", style = MaterialTheme.typography.labelSmall, color = tone.inkSecondary)
                Text("${stats.points.size}", style = MaterialTheme.typography.labelSmall, color = tone.inkSecondary)
            }
        }
    }
}

@Composable
private fun AdoptPetSpeciesDialog(
    currentSpecies: PetSpecies,
    onSelect: (PetSpecies) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = { Text("Chọn Linh Thú đồng hành (10 loài)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PetSpecies.entries.forEach { sp ->
                    val isCurrent = sp == currentSpecies
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("species_option_${sp.id}")
                            .clickable { onSelect(sp) },
                        shape = RoundedCornerShape(4.dp),
                        color = if (isCurrent) tone.surfaceElevated else tone.paperBase,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) tone.inkPrimary else tone.hairline
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PixelPetCanvas(
                                species = sp,
                                stage = 4,
                                inkColor = tone.inkPrimary,
                                animate = false,
                                modifier = Modifier.size(44.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sp.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = tone.inkPrimary
                                )
                                Text(
                                    text = sp.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tone.inkSecondary
                                )
                                Text(
                                    text = "${sp.stageNames.first()} → ${sp.stageNames.last()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tone.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = tone.inkSecondary)
            }
        }
    )
}
