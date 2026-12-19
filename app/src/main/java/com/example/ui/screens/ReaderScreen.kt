package com.example.ui.screens

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BookFormat
import com.example.data.ReaderBlock
import com.example.data.ReflowablePage
import com.example.eink.AmbientLightState
import com.example.eink.EInkSettings
import com.example.eink.eInkOpticalSurface
import com.example.reader.ReaderTtsController
import com.example.ui.ReaderUiState
import com.example.ui.components.EInkSettingsSheet
import com.example.ui.theme.LocalEInkTone
import kotlin.math.abs

enum class ReaderSwipeAction {
    NONE,
    PREV_PAGE,
    NEXT_PAGE
}

/**
 * Classifies a completed drag gesture inside the reader:
 * - Swipe right (dx > 0) or top-to-bottom (dy > 0) -> PREV_PAGE
 * - Swipe left (dx < 0) or bottom-to-top (dy < 0) -> NEXT_PAGE
 */
fun classifyReaderSwipe(
    totalDragX: Float,
    totalDragY: Float,
    thresholdPx: Float
): ReaderSwipeAction {
    val absX = abs(totalDragX)
    val absY = abs(totalDragY)
    if (absX < thresholdPx && absY < thresholdPx) {
        return ReaderSwipeAction.NONE
    }
    return if (absX >= absY) {
        if (totalDragX > 0f) ReaderSwipeAction.PREV_PAGE else ReaderSwipeAction.NEXT_PAGE
    } else {
        if (totalDragY > 0f) ReaderSwipeAction.PREV_PAGE else ReaderSwipeAction.NEXT_PAGE
    }
}

@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    settings: EInkSettings,
    ambientLight: AmbientLightState,
    onViewportChanged: (Float, Float, EInkSettings) -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onToggleChrome: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleTts: () -> Unit,
    onSetSettingsVisible: (Boolean) -> Unit,
    onDismissEyeRest: () -> Unit,
    onUpdateSettings: ((EInkSettings) -> EInkSettings) -> Unit,
    onBack: () -> Unit,
    onScreenVisibilityChanged: (Boolean) -> Unit = {},
    onAppResumedChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val tone = LocalEInkTone.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Pause reading & pet timer whenever leaving ReaderScreen or hiding/backgrounding the app
    DisposableEffect(lifecycleOwner) {
        onScreenVisibilityChanged(true)
        onAppResumedChanged(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> onAppResumedChanged(true)
                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP,
                Lifecycle.Event.ON_DESTROY -> onAppResumedChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onAppResumedChanged(false)
            onScreenVisibilityChanged(false)
        }
    }

    // TTS controller tied to ReaderScreen lifecycle
    val ttsController = remember(context) {
        ReaderTtsController(
            context = context,
            onPageFinished = { onNextPage() }
        )
    }
    val ttsState by ttsController.state.collectAsStateWithLifecycle()

    DisposableEffect(ttsController) {
        onDispose { ttsController.release() }
    }

    LaunchedEffect(uiState.currentPageIndex, uiState.pages) {
        val page = uiState.currentPage
        if (page != null) {
            ttsController.loadPageBlocks(page.blocks, autoStart = ttsState.isPlaying)
        }
    }

    // Kindle-style full-screen immersive system bars
    DisposableEffect(settings.immersiveReaderMode, view) {
        val activity = view.context as? Activity
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (settings.immersiveReaderMode && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val swipeThresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    val latestOnPrevPage by rememberUpdatedState(onPrevPage)
    val latestOnNextPage by rememberUpdatedState(onNextPage)
    val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .eInkOpticalSurface(settings, ambientLight)
            .background(if (uiState.isFlashing) tone.inkPrimary else tone.paperBase)
            .pointerInput(swipeThresholdPx) {
                var totalDrag = Offset.Zero
                detectDragGestures(
                    onDragStart = { totalDrag = Offset.Zero },
                    onDragCancel = { totalDrag = Offset.Zero },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        when (classifyReaderSwipe(totalDrag.x, totalDrag.y, swipeThresholdPx)) {
                            ReaderSwipeAction.PREV_PAGE -> latestOnPrevPage()
                            ReaderSwipeAction.NEXT_PAGE -> latestOnNextPage()
                            ReaderSwipeAction.NONE -> Unit
                        }
                        totalDrag = Offset.Zero
                    }
                )
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    when {
                        offset.x < w * 0.28f -> latestOnPrevPage()
                        offset.x > w * 0.72f -> latestOnNextPage()
                        else -> latestOnToggleChrome()
                    }
                }
            }
    ) {
        if (!uiState.isFlashing) {
            // Main discrete page content (zero vertical scroll!)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = settings.marginDp.dp)
                    .padding(top = 18.dp, bottom = 36.dp)
            ) {
                val widthDp = maxWidth.value
                val heightDp = maxHeight.value

                LaunchedEffect(widthDp, heightDp, settings.fontSizeSp, settings.lineHeightMult, settings.fontChoice) {
                    onViewportChanged(widthDp, heightDp, settings)
                }

                // Subtle ghosting layer of previous page (0.5% - 1.5% opacity)
                if (uiState.showGhosting && uiState.previousPage != null && !uiState.isImagePagedMode) {
                    ReflowablePageCanvas(
                        page = uiState.previousPage,
                        settings = settings,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(settings.ghostingIntensity.coerceIn(0.005f, 0.03f))
                    )
                }

                when {
                    uiState.isLoading -> {
                        Text(
                            text = "Đang mở sách...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tone.inkSecondary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    uiState.errorMessage != null -> {
                        Text(
                            text = uiState.errorMessage,
                            style = MaterialTheme.typography.bodyLarge,
                            color = tone.inkPrimary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    uiState.isImagePagedMode -> {
                        val bmp = uiState.pdfBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Trang PDF ${uiState.currentPageIndex + 1}",
                                contentScale = ContentScale.Fit,
                                colorFilter = grayscaleFilter,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = "Đang kết xuất trang PDF...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tone.inkSecondary,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                    uiState.currentPage != null -> {
                        ReflowablePageCanvas(
                            page = uiState.currentPage!!,
                            settings = settings,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Bottom footer (percentage • pages left in chapter • EMA ETA) — scaled ~1.5x
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = settings.marginDp.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.currentPage?.chapterTitle ?: uiState.book?.title.orEmpty(),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    color = tone.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = uiState.footerSummary.ifEmpty {
                        "Trang ${uiState.currentPageIndex + 1}/${uiState.totalPages}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 15.sp, lineHeight = 19.sp),
                    color = tone.inkSecondary,
                    maxLines = 1
                )
            }

            // Floating top reader menu bar — enlarged 1.5x with spacious 2-row layout
            if (uiState.showChrome) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    color = tone.paperBase,
                    border = BorderStroke(1.5.dp, tone.inkPrimary)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier
                                    .size(64.dp)
                                    .testTag("reader_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Quay lại thư viện",
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = uiState.book?.title.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 21.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = tone.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Trang ${uiState.currentPageIndex + 1} / ${uiState.totalPages}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 16.sp,
                                        lineHeight = 20.sp
                                    ),
                                    color = tone.inkSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = tone.hairline)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ReaderMenuActionTile(
                                icon = if (uiState.isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                label = if (uiState.isBookmarked) "Đã lưu" else "Dấu trang",
                                contentDescription = if (uiState.isBookmarked) "Bỏ dấu trang" else "Lưu dấu trang",
                                selected = uiState.isBookmarked,
                                testTag = "reader_bookmark_button",
                                modifier = Modifier.weight(1f),
                                onClick = onToggleBookmark
                            )
                            if (!uiState.isImagePagedMode) {
                                ReaderMenuActionTile(
                                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                                    label = "Đọc TTS",
                                    contentDescription = "Đọc thành tiếng TTS",
                                    selected = uiState.showTtsBar,
                                    testTag = "reader_tts_button",
                                    modifier = Modifier.weight(1f),
                                    onClick = onToggleTts
                                )
                            }
                            ReaderMenuActionTile(
                                icon = Icons.Filled.Tune,
                                label = "Cài đặt",
                                contentDescription = "Cài đặt hiển thị",
                                selected = false,
                                testTag = "reader_settings_button",
                                modifier = Modifier.weight(1f),
                                onClick = { onSetSettingsVisible(true) }
                            )
                        }
                    }
                }
            }

            // TTS Playback Control Bar — enlarged ~1.5x
            if (uiState.showTtsBar && !uiState.isImagePagedMode) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 14.dp, vertical = 42.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    shape = RoundedCornerShape(10.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.5.dp, tone.inkPrimary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TTS (${ttsState.detectedLanguage.uppercase()}) • Câu ${ttsState.currentSentenceIndex + 1}/${ttsState.totalSentences.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 18.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = tone.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    ttsController.pause()
                                    onToggleTts()
                                },
                                modifier = Modifier.size(60.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Đóng TTS",
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        if (ttsState.currentSentencePreview.isNotBlank()) {
                            Text(
                                text = ttsState.currentSentencePreview,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 16.sp,
                                    lineHeight = 22.sp
                                ),
                                color = tone.inkSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { ttsController.previousSentence() },
                                    modifier = Modifier
                                        .size(60.dp)
                                        .testTag("tts_prev_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = "Câu trước",
                                        tint = tone.inkPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { ttsController.playPause() },
                                    modifier = Modifier
                                        .size(60.dp)
                                        .testTag("tts_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (ttsState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (ttsState.isPlaying) "Tạm dừng" else "Phát",
                                        tint = tone.inkPrimary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { ttsController.nextSentence() },
                                    modifier = Modifier
                                        .size(60.dp)
                                        .testTag("tts_next_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = "Câu sau",
                                        tint = tone.inkPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.8f, 1.0f, 1.25f, 1.5f).forEach { rate ->
                                val active = kotlin.math.abs(ttsState.speechRate - rate) < 0.05f
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 52.dp)
                                        .clickable { ttsController.setSpeechRate(rate) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (active) tone.inkPrimary else tone.paperBase,
                                    border = BorderStroke(1.dp, if (active) tone.inkPrimary else tone.hairline)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = "${rate}×",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 16.sp,
                                                lineHeight = 20.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = if (active) tone.paperBase else tone.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Static monochrome 20-20-20 Eye Rest Banner (no vibration, no flashing)
            if (uiState.eyeRestState.isResting) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(16.dp)
                        .testTag("eye_rest_banner")
                        .clickable { onDismissEyeRest() },
                    shape = RoundedCornerShape(4.dp),
                    color = tone.paperBase,
                    border = BorderStroke(1.5.dp, tone.inkPrimary)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = "Nghỉ mắt 20-20-20",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkPrimary
                        )
                        Text(
                            text = "Nhìn xa 6m • còn ${uiState.eyeRestState.remainingRestSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary
                        )
                    }
                }
            }
        }
    }

    if (uiState.showSettings) {
        EInkSettingsSheet(
            settings = settings,
            ambientLight = ambientLight,
            showReaderControls = true,
            onUpdate = onUpdateSettings,
            onDismiss = { onSetSettingsVisible(false) }
        )
    }
}

@Composable
private fun ReflowablePageCanvas(
    page: ReflowablePage,
    settings: EInkSettings,
    modifier: Modifier = Modifier
) {
    val tone = LocalEInkTone.current
    val fontFamily = settings.fontChoice.fontFamily
    val bodySize = settings.fontSizeSp.sp
    val bodyLineHeight = (settings.fontSizeSp * settings.lineHeightMult).sp
    val textAlign = if (settings.justifyText) TextAlign.Justify else TextAlign.Start

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy((settings.fontSizeSp * 0.55f).dp)
    ) {
        page.blocks.forEach { block ->
            when (block) {
                is ReaderBlock.Heading -> {
                    Text(
                        text = block.text,
                        fontFamily = fontFamily,
                        fontSize = (settings.fontSizeSp + 4f).sp,
                        lineHeight = ((settings.fontSizeSp + 4f) * 1.28f).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tone.inkPrimary,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }
                is ReaderBlock.Paragraph -> {
                    Text(
                        text = block.text,
                        fontFamily = fontFamily,
                        fontSize = bodySize,
                        lineHeight = bodyLineHeight,
                        color = tone.inkPrimary,
                        textAlign = textAlign,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ReaderBlock.Quote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(42.dp)
                                .background(tone.inkSecondary)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = block.text,
                            fontFamily = fontFamily,
                            fontSize = (settings.fontSizeSp - 0.5f).sp,
                            lineHeight = bodyLineHeight,
                            fontStyle = FontStyle.Italic,
                            color = tone.inkSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                ReaderBlock.Divider -> {
                    HorizontalDivider(
                        color = tone.hairline,
                        thickness = 1.dp,
                        modifier = Modifier
                            .padding(vertical = 6.dp, horizontal = 36.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderMenuActionTile(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tone = LocalEInkTone.current
    val bgColor = if (selected) tone.inkPrimary else tone.surfaceElevated
    val fgColor = if (selected) tone.paperBase else tone.inkPrimary
    val borderColor = if (selected) tone.inkPrimary else tone.hairline

    Surface(
        modifier = modifier
            .heightIn(min = 68.dp)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fgColor,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
