package com.example.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BookEntity
import com.example.data.BookFormat
import com.example.data.BookRepository
import com.example.data.BookmarkEntity
import com.example.data.ParsedBookContent
import com.example.data.ReaderBlock
import com.example.data.ReadingDayEntity
import com.example.data.ReflowablePage
import com.example.eink.EInkSettings
import com.example.eink.EInkSettingsStore
import com.example.reader.EyeRestState
import com.example.reader.EyeRestTracker
import com.example.reader.MonthlyReadingStats
import com.example.reader.PdfMarginCropper
import com.example.reader.ReadingPaceTracker
import com.example.reader.TextPaginator
import com.example.stats.PetLifecycleEngine
import com.example.stats.PetSpecies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Prevents background or exited-screen farming of reading hours and pet evolution time.
 * The timer only ticks when the reader screen is visible, the app is RESUMED in the
 * foreground, and the book has loaded without error.
 */
class ReadingSessionTimerGate {
    var isScreenVisible: Boolean = false
        private set
    var isAppResumed: Boolean = false
        private set
    var isBookReady: Boolean = false
        private set

    val canCount: Boolean
        get() = isScreenVisible && isAppResumed && isBookReady

    fun setScreenVisible(visible: Boolean): Boolean {
        isScreenVisible = visible
        return canCount
    }

    fun setAppResumed(resumed: Boolean): Boolean {
        isAppResumed = resumed
        return canCount
    }

    fun setBookReady(ready: Boolean): Boolean {
        isBookReady = ready
        return canCount
    }
}

data class ReaderUiState(
    val isLoading: Boolean = true,
    val book: BookEntity? = null,
    val pages: List<ReflowablePage> = emptyList(),
    val currentPageIndex: Int = 0,
    val previousPage: ReflowablePage? = null,
    val showGhosting: Boolean = false,
    val isFlashing: Boolean = false,
    val showChrome: Boolean = false,
    val showSettings: Boolean = false,
    val showTtsBar: Boolean = false,
    val isBookmarked: Boolean = false,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val footerSummary: String = "",
    val eyeRestState: EyeRestState = EyeRestState(),
    val pdfBitmap: Bitmap? = null,
    val pdfTotalPages: Int = 0,
    val errorMessage: String? = null
) {
    val isImagePagedMode: Boolean
        get() = book?.format == BookFormat.PDF || (book?.format == BookFormat.CBR && pdfTotalPages > 0)
    val currentPage: ReflowablePage? get() = pages.getOrNull(currentPageIndex)
    val totalPages: Int get() = if (isImagePagedMode) pdfTotalPages.coerceAtLeast(1) else pages.size.coerceAtLeast(1)
}

class ReaderViewModel(
    private val bookId: String,
    private val initialPageArg: Int?,
    private val repository: BookRepository,
    private val settingsStore: EInkSettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var loadedContent: ParsedBookContent? = null
    private var lastPaginationSignature: String = ""
    private var pagesSinceFullRefresh = 0
    private var pageEnterTimeMs = System.currentTimeMillis()
    private val paceTracker = ReadingPaceTracker()
    private val eyeRestTracker = EyeRestTracker()

    private var timerJob: Job? = null
    private val timerGate = ReadingSessionTimerGate()
    private val flushMutex = Mutex()
    private var pdfFileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var lastPdfAutoCrop: Boolean? = null

    private var currentSettings: EInkSettings = EInkSettings()
    private var sessionAccumSeconds = 0L
    private var sessionAccumWords = 0L

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { s ->
                val prevCrop = currentSettings.pdfAutoCrop
                currentSettings = s
                if (loadedContent != null && _uiState.value.book?.format == BookFormat.PDF && prevCrop != s.pdfAutoCrop) {
                    renderPdfPage(_uiState.value.currentPageIndex, s.pdfAutoCrop)
                }
            }
        }
        viewModelScope.launch {
            repository.observeBookmarks(bookId).collect { list ->
                val pageIdx = _uiState.value.currentPageIndex
                _uiState.value = _uiState.value.copy(
                    bookmarks = list,
                    isBookmarked = list.any { it.pageIndex == pageIdx }
                )
            }
        }
        loadBook()
    }

    private fun loadBook() {
        viewModelScope.launch {
            val book = repository.getBookById(bookId)
            if (book == null) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = "Không tìm thấy cuốn sách."
                )
                return@launch
            }
            val content = repository.loadBookContent(book)
            loadedContent = content
            val startPage = (initialPageArg ?: book.currentPage).coerceAtLeast(0)

            if (book.format == BookFormat.PDF) {
                openPdf(book)
                val safePage = startPage.coerceIn(0, (content.totalPdfPages - 1).coerceAtLeast(0))
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    book = book,
                    currentPageIndex = safePage,
                    pdfTotalPages = content.totalPdfPages.coerceAtLeast(1),
                    footerSummary = computeFooterSummary(safePage, content.totalPdfPages.coerceAtLeast(1), emptyList())
                )
                renderPdfPage(safePage, currentSettings.pdfAutoCrop)
            } else if (book.format == BookFormat.CBR && content.totalPdfPages > 0) {
                val safePage = startPage.coerceIn(0, (content.totalPdfPages - 1).coerceAtLeast(0))
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    book = book,
                    currentPageIndex = safePage,
                    pdfTotalPages = content.totalPdfPages,
                    footerSummary = computeFooterSummary(safePage, content.totalPdfPages, emptyList())
                )
                renderComicPage(book, safePage)
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    book = book,
                    currentPageIndex = startPage
                )
            }
            pageEnterTimeMs = System.currentTimeMillis()
            timerGate.setBookReady(true)
            syncTimerWithGate()
        }
    }

    private suspend fun openPdf(book: BookEntity) = withContext(Dispatchers.IO) {
        closePdf()
        runCatching {
            val file = File(book.sourcePath)
            if (file.exists()) {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                pdfFileDescriptor = pfd
                pdfRenderer = PdfRenderer(pfd)
            }
        }
    }

    private fun closePdf() {
        runCatching { pdfRenderer?.close() }
        runCatching { pdfFileDescriptor?.close() }
        pdfRenderer = null
        pdfFileDescriptor = null
    }

    private fun renderPdfPage(pageIndex: Int, autoCrop: Boolean) {
        lastPdfAutoCrop = autoCrop
        viewModelScope.launch(Dispatchers.IO) {
            val renderer = pdfRenderer ?: return@launch
            if (pageIndex !in 0 until renderer.pageCount) return@launch
            val rawBitmap = runCatching {
                renderer.openPage(pageIndex).use { page ->
                    val scale = 2
                    val w = (page.width * scale).coerceIn(600, 1600)
                    val h = (page.height * scale).coerceIn(800, 2200)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(AndroidColor.rgb(232, 230, 225))
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }.getOrNull() ?: return@launch

            val finalBitmap = if (autoCrop) {
                PdfMarginCropper.cropBitmapIfHelpful(rawBitmap)
            } else rawBitmap

            _uiState.value = _uiState.value.copy(pdfBitmap = finalBitmap)
        }
    }

    private fun renderComicPage(book: BookEntity, pageIndex: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(book.sourcePath)
            val bmp = com.example.data.BookParsers.renderComicPage(file, pageIndex, maxDim = 1600)
                ?: return@launch
            _uiState.value = _uiState.value.copy(pdfBitmap = bmp)
        }
    }

    fun onViewportChanged(
        contentWidthDp: Float,
        contentHeightDp: Float,
        settings: EInkSettings
    ) {
        val content = loadedContent ?: return
        val book = _uiState.value.book ?: return
        if (_uiState.value.isImagePagedMode) return

        val signature = "${contentWidthDp.toInt()}x${contentHeightDp.toInt()}_${settings.fontSizeSp}_${settings.lineHeightMult}_${settings.fontChoice.id}"
        if (signature == lastPaginationSignature && _uiState.value.pages.isNotEmpty()) return
        lastPaginationSignature = signature

        viewModelScope.launch {
            val oldPages = _uiState.value.pages
            val oldIndex = _uiState.value.currentPageIndex
            val ratio = if (oldPages.size > 1) oldIndex.toFloat() / (oldPages.size - 1).toFloat() else null

            val newPages = withContext(Dispatchers.Default) {
                TextPaginator.paginate(
                    chapters = content.chapters,
                    contentWidthDp = contentWidthDp,
                    contentHeightDp = contentHeightDp,
                    fontSizeSp = settings.fontSizeSp,
                    lineHeightMult = settings.lineHeightMult
                )
            }
            if (newPages.isEmpty()) return@launch
            val targetIndex = when {
                ratio != null -> (ratio * (newPages.size - 1)).toInt()
                else -> oldIndex
            }.coerceIn(0, newPages.lastIndex)

            val footer = computeFooterSummary(targetIndex, newPages.size, newPages)
            val bookmarked = _uiState.value.bookmarks.any { it.pageIndex == targetIndex }
            _uiState.value = _uiState.value.copy(
                pages = newPages,
                currentPageIndex = targetIndex,
                footerSummary = footer,
                isBookmarked = bookmarked
            )
            repository.saveProgress(
                bookId = book.id,
                pageIndex = targetIndex,
                totalPages = newPages.size,
                chapterIndex = newPages[targetIndex].chapterIndex
            )
        }
    }

    fun nextPage() = turnPage(delta = 1)
    fun prevPage() = turnPage(delta = -1)

    private fun turnPage(delta: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val total = state.totalPages
        val target = (state.currentPageIndex + delta).coerceIn(0, (total - 1).coerceAtLeast(0))
        if (target == state.currentPageIndex) return

        // Update EMA reading pace
        val now = System.currentTimeMillis()
        val elapsedMs = now - pageEnterTimeMs
        val updatedPace = paceTracker.recordPageDuration(elapsedMs)
        pageEnterTimeMs = now
        if (updatedPace != null) {
            viewModelScope.launch {
                settingsStore.update { it.copy(avgSecondsPerPage = updatedPace) }
            }
        }

        // Accumulate words read when advancing forward
        if (delta > 0 && !state.isImagePagedMode) {
            state.currentPage?.let { prev ->
                sessionAccumWords += prev.wordCount
            }
        } else if (delta > 0) {
            sessionAccumWords += 220
        }

        // Behavioral E-Ink refresh / ghosting simulation
        pagesSinceFullRefresh++
        val shouldFlash = pagesSinceFullRefresh >= currentSettings.fullRefreshInterval
        val previousPageSnapshot = if (shouldFlash || !currentSettings.ghostingEnabled) null else state.currentPage

        if (shouldFlash) {
            pagesSinceFullRefresh = 0
        }

        val footer = computeFooterSummary(target, total, state.pages)
        val bookmarked = state.bookmarks.any { it.pageIndex == target }

        _uiState.value = state.copy(
            currentPageIndex = target,
            previousPage = previousPageSnapshot,
            showGhosting = previousPageSnapshot != null && currentSettings.ghostingEnabled,
            isFlashing = shouldFlash,
            footerSummary = footer,
            isBookmarked = bookmarked,
            showChrome = false
        )

        if (shouldFlash) {
            viewModelScope.launch {
                delay(currentSettings.refreshFlashMs.toLong().coerceIn(40L, 80L))
                _uiState.value = _uiState.value.copy(isFlashing = false)
            }
        }

        if (book.format == BookFormat.PDF) {
            renderPdfPage(target, currentSettings.pdfAutoCrop)
        } else if (book.format == BookFormat.CBR && state.pdfTotalPages > 0) {
            renderComicPage(book, target)
        }

        val chapterIdx = state.pages.getOrNull(target)?.chapterIndex ?: 0
        viewModelScope.launch {
            repository.saveProgress(book.id, target, total, chapterIdx)
        }
    }

    fun jumpToPage(index: Int) {
        val state = _uiState.value
        val book = state.book ?: return
        val total = state.totalPages
        val target = index.coerceIn(0, (total - 1).coerceAtLeast(0))
        _uiState.value = state.copy(
            currentPageIndex = target,
            footerSummary = computeFooterSummary(target, total, state.pages),
            isBookmarked = state.bookmarks.any { it.pageIndex == target },
            showChrome = false
        )
        if (book.format == BookFormat.PDF) {
            renderPdfPage(target, currentSettings.pdfAutoCrop)
        } else if (book.format == BookFormat.CBR && state.pdfTotalPages > 0) {
            renderComicPage(book, target)
        }
        viewModelScope.launch {
            repository.saveProgress(
                bookId = book.id,
                pageIndex = target,
                totalPages = total,
                chapterIndex = state.pages.getOrNull(target)?.chapterIndex ?: 0
            )
        }
    }

    fun toggleChrome() {
        _uiState.value = _uiState.value.copy(showChrome = !_uiState.value.showChrome)
    }

    fun setSettingsVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showSettings = visible)
    }

    fun toggleTtsBar() {
        _uiState.value = _uiState.value.copy(showTtsBar = !_uiState.value.showTtsBar)
    }

    fun dismissEyeRest() {
        eyeRestTracker.dismiss()
        _uiState.value = _uiState.value.copy(eyeRestState = eyeRestTracker.currentState)
    }

    fun toggleBookmark() {
        val state = _uiState.value
        val book = state.book ?: return
        val page = state.currentPage
        val chapterTitle = page?.chapterTitle ?: "Trang ${state.currentPageIndex + 1}"
        val snippet = page?.blocks?.firstOrNull()?.let { block ->
            when (block) {
                is ReaderBlock.Heading -> block.text
                is ReaderBlock.Paragraph -> block.text
                is ReaderBlock.Quote -> block.text
                ReaderBlock.Divider -> ""
            }
        } ?: "Trang ${state.currentPageIndex + 1}"

        viewModelScope.launch {
            repository.toggleBookmark(book.id, state.currentPageIndex, chapterTitle, snippet)
        }
    }

    private fun computeFooterSummary(
        pageIndex: Int,
        totalPages: Int,
        pages: List<ReflowablePage>
    ): String {
        val pagesLeftInChapter = if (pages.isNotEmpty()) {
            val chIdx = pages.getOrNull(pageIndex)?.chapterIndex ?: 0
            val lastInChapter = pages.indexOfLast { it.chapterIndex == chIdx }
            if (lastInChapter >= pageIndex) lastInChapter - pageIndex else 0
        } else {
            (totalPages - 1 - pageIndex).coerceAtLeast(0)
        }
        return paceTracker.formatFooterSummary(pageIndex, totalPages, pagesLeftInChapter)
    }

    fun setScreenVisible(visible: Boolean) {
        val wasCounting = timerGate.canCount
        timerGate.setScreenVisible(visible)
        syncTimerWithGate(wasCounting)
    }

    fun setAppResumed(resumed: Boolean) {
        val wasCounting = timerGate.canCount
        timerGate.setAppResumed(resumed)
        syncTimerWithGate(wasCounting)
    }

    private fun syncTimerWithGate(wasCounting: Boolean = timerJob?.isActive == true) {
        if (timerGate.canCount) {
            if (!wasCounting) {
                pageEnterTimeMs = System.currentTimeMillis()
            }
            startReadingTimer()
        } else {
            stopReadingTimerAndFlush()
        }
    }

    private fun startReadingTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (timerGate.canCount) {
                delay(1000L)
                if (!timerGate.canCount) break
                sessionAccumSeconds += 1L

                if (currentSettings.eyeRest202020) {
                    val rest = eyeRestTracker.tick(1)
                    if (rest != _uiState.value.eyeRestState) {
                        _uiState.value = _uiState.value.copy(eyeRestState = rest)
                    }
                } else if (_uiState.value.eyeRestState.isResting) {
                    eyeRestTracker.reset()
                    _uiState.value = _uiState.value.copy(eyeRestState = EyeRestState())
                }

                // Flush reading stats & pet credit every 15 seconds
                if (sessionAccumSeconds >= 15L) {
                    flushReadingSession()
                }
            }
        }
    }

    private fun stopReadingTimerAndFlush() {
        timerJob?.cancel()
        timerJob = null
        if (sessionAccumSeconds > 0L || sessionAccumWords > 0L) {
            viewModelScope.launch {
                flushReadingSession()
            }
        }
    }

    private fun drainPendingSession(): Pair<Long, Long> {
        val secs = sessionAccumSeconds
        val words = sessionAccumWords
        sessionAccumSeconds = 0L
        sessionAccumWords = 0L
        return secs to words
    }

    private suspend fun flushReadingSession() {
        val (secs, words) = drainPendingSession()
        if (secs <= 0L && words <= 0L) return
        flushMutex.withLock {
            persistReadingDelta(secs, words)
        }
    }

    private suspend fun persistReadingDelta(secs: Long, words: Long) {
        val now = System.currentTimeMillis()
        val dayKey = MonthlyReadingStats.dateKeyFor(now)

        val currentPet = repository.getActivePetOnce()
            ?: PetLifecycleEngine.createNewPet(PetSpecies.INK_DRAGON, now, dayKey)
        val petResult = PetLifecycleEngine.recordReading(currentPet, secs, now, dayKey)
        repository.upsertActivePet(petResult.pet)
        petResult.newlyMatured?.let { matured ->
            repository.insertMaturedPet(matured)
        }

        val existingDay = repository.getReadingDay(dayKey) ?: ReadingDayEntity(dateKey = dayKey)
        repository.upsertReadingDay(
            existingDay.copy(
                secondsRead = existingDay.secondsRead + secs,
                wordsRead = existingDay.wordsRead + words,
                petCreditedSeconds = existingDay.petCreditedSeconds + petResult.newlyCreditedSeconds,
                updatedAt = now
            )
        )
    }

    override fun onCleared() {
        timerGate.setScreenVisible(false)
        timerGate.setAppResumed(false)
        timerJob?.cancel()
        timerJob = null
        closePdf()
        val (secs, words) = drainPendingSession()
        if (secs > 0L || words > 0L) {
            // Fire-and-forget flush before cleared
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                flushMutex.withLock {
                    persistReadingDelta(secs, words)
                }
            }
        }
        super.onCleared()
    }

    companion object {
        fun factory(
            bookId: String,
            initialPage: Int?,
            repository: BookRepository,
            settingsStore: EInkSettingsStore
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ReaderViewModel(bookId, initialPage, repository, settingsStore) as T
                }
            }
    }
}
