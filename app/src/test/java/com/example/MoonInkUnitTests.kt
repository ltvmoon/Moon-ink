package com.example

import com.example.data.BookIndexEntry
import com.example.data.BookTitleJsonIndex
import com.example.data.ReaderBlock
import com.example.data.ReadingDayEntity
import com.example.eink.AmbientLightCurve
import com.example.reader.EyeRestState
import com.example.reader.EyeRestTracker
import com.example.reader.MonthlyReadingStats
import com.example.reader.PdfMarginCropper
import com.example.reader.ReaderTtsController
import com.example.reader.ReadingPaceTracker
import com.example.stats.PetLifecycleEngine
import com.example.stats.PetSpecies
import com.example.stats.PixelPetSprites
import com.example.ui.LibraryViewModel
import com.example.ui.theme.EInkPaperTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MoonInkUnitTests {

    @Test
    fun paperTones_neverContainPureWhiteOrPureBlack() {
        for (tone in EInkPaperTone.entries) {
            val colors = listOf(
                tone.paperBaseHex,
                tone.surfaceElevatedHex,
                tone.inkPrimaryHex,
                tone.inkSecondaryHex,
                tone.hairlineHex
            )
            for (c in colors) {
                val rgb = c and 0x00FFFFFFL
                assertTrue("${tone.id} contains pure white #FFFFFF", rgb != 0xFFFFFFL)
                assertTrue("${tone.id} contains pure black #000000", rgb != 0x000000L)
            }
        }
    }

    @Test
    fun ambientLightCurve_darkReducesGainAndIncreasesDim_brightClearsDim() {
        val dark = AmbientLightCurve.compute(lux = 2f, isDarkTone = false)
        val bright = AmbientLightCurve.compute(lux = 1200f, isDarkTone = false)
        assertTrue(dark.reflectanceGain < bright.reflectanceGain)
        assertTrue(dark.autoDimAlpha > 0.25f)
        assertEquals(0f, bright.autoDimAlpha, 0.0001f)
    }

    @Test
    fun tts_extractSentences_splitsHeadingsAndSentences() {
        val blocks = listOf(
            ReaderBlock.Heading("Chương I — Mặt Giấy"),
            ReaderBlock.Paragraph("Câu thứ nhất. Câu thứ hai! Câu thứ ba?")
        )
        val extracted = ReaderTtsController.extractSentences(blocks)
        assertEquals(4, extracted.size)
        assertEquals("Chương I — Mặt Giấy", extracted[0])
        assertEquals("Câu thứ nhất.", extracted[1])
        assertEquals("Câu thứ hai!", extracted[2])
        assertEquals("Câu thứ ba?", extracted[3])
    }

    @Test
    fun jsonIndex_handlesQuotesAndVietnameseAccentInsensitiveSearch() {
        val entries = listOf(
            BookIndexEntry(
                id = "1",
                title = "Đường Về \"Ánh Trăng\"",
                author = "Nguyễn Văn Đức",
                normalizedTitle = BookTitleJsonIndex.normalizeVietnamese("Đường Về \"Ánh Trăng\""),
                normalizedAuthor = BookTitleJsonIndex.normalizeVietnamese("Nguyễn Văn Đức")
            ),
            BookIndexEntry(
                id = "2",
                title = "Silent Ink",
                author = "Marcus Aurelius",
                normalizedTitle = BookTitleJsonIndex.normalizeVietnamese("Silent Ink"),
                normalizedAuthor = BookTitleJsonIndex.normalizeVietnamese("Marcus Aurelius")
            )
        )
        val json = BookTitleJsonIndex.toSafeJson(entries)
        val parsed = BookTitleJsonIndex.parseSafeJson(json)
        assertEquals(2, parsed.size)
        assertEquals("Đường Về \"Ánh Trăng\"", parsed[0].title)

        val match1 = BookTitleJsonIndex.filterMatchingIds(parsed, "duong ve anh trang")
        assertEquals(setOf("1"), match1)
        val match2 = BookTitleJsonIndex.filterMatchingIds(parsed, "nguyen van duc")
        assertEquals(setOf("1"), match2)
    }

    @Test
    fun libraryPagination_limitsToTenAndClampsIndex() {
        val books = (1..23).toList()
        val p0 = LibraryViewModel.paginateBooks(books, 0)
        assertEquals(10, p0.items.size)
        assertEquals(3, p0.totalPages)
        assertEquals(0, p0.currentPage)

        val pLast = LibraryViewModel.paginateBooks(books, 99)
        assertEquals(2, pLast.currentPage)
        assertEquals(3, pLast.items.size)
        assertEquals(listOf(21, 22, 23), pLast.items)

        val pNeg = LibraryViewModel.paginateBooks(books, -5)
        assertEquals(0, pNeg.currentPage)
    }

    @Test
    fun readingPaceTracker_filtersBadSamplesAndUpdatesEma() {
        val tracker = ReadingPaceTracker(initialSecondsPerPage = 40f)
        // Too short (< 3s)
        assertNull(tracker.recordPageDuration(1500L))
        // Too long (> 5m)
        assertNull(tracker.recordPageDuration(400_000L))
        assertEquals(40f, tracker.avgSecondsPerPage, 0.01f)

        // First valid sample uses alpha = 0.45
        val first = tracker.recordPageDuration(60_000L)
        assertNotNull(first)
        assertEquals(40f * 0.55f + 60f * 0.45f, tracker.avgSecondsPerPage, 0.01f)

        // Subsequent valid sample uses alpha = 0.28
        val prev = tracker.avgSecondsPerPage
        tracker.recordPageDuration(50_000L)
        assertEquals(prev * 0.72f + 50f * 0.28f, tracker.avgSecondsPerPage, 0.01f)

        val summary = tracker.formatFooterSummary(currentPageIndex = 4, totalPages = 10, pagesLeftInChapter = 2)
        assertTrue(summary.contains("50%"))
        assertTrue(summary.contains("Còn 2 tr. chương"))
    }

    @Test
    fun eyeRestTracker_triggersAt1200AndCountsDown20Seconds() {
        val tracker = EyeRestTracker()
        val before = tracker.tick(1199)
        assertFalse(before.isResting)

        val triggered = tracker.tick(1)
        assertTrue(triggered.isResting)
        assertEquals(EyeRestState.REST_DURATION_SECONDS, triggered.remainingRestSeconds)

        val mid = tracker.tick(10)
        assertTrue(mid.isResting)
        assertEquals(10, mid.remainingRestSeconds)

        val reset = tracker.tick(10)
        assertFalse(reset.isResting)
        assertEquals(0, reset.accumulatedSeconds)
    }

    @Test
    fun pdfMarginCropper_skipsBlankAndCropsTextBlock() {
        val w = 100
        val h = 100
        val white = 0xFFFFFFFF.toInt()
        val ink = 0xFF222222.toInt()

        val blank = IntArray(w * h) { white }
        assertNull(PdfMarginCropper.computeContentBounds(blank, w, h))

        val page = IntArray(w * h) { white }
        for (y in 25 until 75) {
            for (x in 25 until 75) {
                page[y * w + x] = ink
            }
        }
        val bounds = PdfMarginCropper.computeContentBounds(page, w, h)
        assertNotNull(bounds)
        assertTrue(bounds!!.left in 18..26)
        assertTrue(bounds.top in 18..26)
        assertTrue(bounds.right in 74..84)
        assertTrue(bounds.bottom in 74..84)
    }

    @Test
    fun petLifecycle_enforces30mMin_2hCap_8hCooldown_5hEvolution_48hDecay() {
        val startMs = 1_700_000_000_000L
        var pet = PetLifecycleEngine.createNewPet(PetSpecies.INK_DRAGON, startMs, "2026-12-01")

        // Under 30 minutes -> 0 credited
        var res = PetLifecycleEngine.recordReading(pet, 1200L, startMs + 1000L, "2026-12-01")
        pet = res.pet
        assertEquals(0L, res.newlyCreditedSeconds)
        assertEquals(0L, pet.totalCreditedSeconds)

        // Crossing 30 minutes -> ALL 1800s credited retroactively!
        res = PetLifecycleEngine.recordReading(pet, 600L, startMs + 2000L, "2026-12-01")
        pet = res.pet
        assertEquals(1800L, res.newlyCreditedSeconds)
        assertEquals(1800L, pet.totalCreditedSeconds)

        // Reading 2 more hours hits 2h cap (7200s) and triggers 8h cooldown
        res = PetLifecycleEngine.recordReading(pet, 7200L, startMs + 3000L, "2026-12-01")
        pet = res.pet
        assertEquals(7200L, pet.dailyCreditedSeconds)
        assertTrue(PetLifecycleEngine.isResting(pet, startMs + 4000L))

        // While resting, no credit is added
        res = PetLifecycleEngine.recordReading(pet, 1800L, startMs + 10_000L, "2026-12-01")
        assertEquals(0L, res.newlyCreditedSeconds)

        // Advance across days to evolve to maturity (20h = 72000s)
        var t = startMs
        var maturedFound = false
        for (day in 2..12) {
            t += 24L * 3600L * 1000L
            val dayKey = "2026-12-${day.toString().padStart(2, '0')}"
            res = PetLifecycleEngine.recordReading(pet, 7200L, t, dayKey)
            pet = res.pet
            if (res.newlyMatured != null) {
                maturedFound = true
                break
            }
        }
        assertTrue(maturedFound)
        assertTrue(pet.isMatured)
        assertEquals(4, pet.evolutionStage)

        // Test 48h decay: stage 1 -> stage 0 -> dead
        val stage1Pet = PetLifecycleEngine.createNewPet(PetSpecies.PAPER_FOX, startMs, "2026-12-01")
            .copy(evolutionStage = 1, totalCreditedSeconds = 18_000L, lastReadAtMs = startMs, lastDecayCheckAtMs = startMs)
        val after48h = PetLifecycleEngine.evaluateDecay(stage1Pet, startMs + PetLifecycleEngine.DECAY_INTERVAL_MS, "2026-12-03")
        assertEquals(0, after48h.evolutionStage)
        assertFalse(after48h.isDead)

        val after96h = PetLifecycleEngine.evaluateDecay(after48h, startMs + 2 * PetLifecycleEngine.DECAY_INTERVAL_MS, "2026-12-05")
        assertTrue(after96h.isDead)
    }

    @Test
    fun monthlyReadingStats_computesStreakWeekHoursAndWpm() {
        val days = listOf(
            ReadingDayEntity("2026-12-17", secondsRead = 1800L, wordsRead = 4500L),
            ReadingDayEntity("2026-12-18", secondsRead = 3600L, wordsRead = 9000L),
            ReadingDayEntity("2026-12-19", secondsRead = 1800L, wordsRead = 4500L)
        )
        val stats = MonthlyReadingStats.compute(days, year = 2026, monthZeroIndexed = 11, referenceDateKey = "2026-12-19")
        assertEquals(3, stats.streakDays)
        assertEquals(2.0f, stats.last7DaysHours, 0.01f)
        assertEquals(150, stats.averageWpm)
        assertEquals(31, stats.points.size)
    }

    @Test
    fun pixelPetSprites_all10Species5StagesValid16x16() {
        assertEquals(10, PetSpecies.entries.size)
        val allowedChars = setOf('.', '1', '2', '3')
        val extended = setOf(
            PetSpecies.WHITE_TIGER,
            PetSpecies.SCROLL_DRAGON,
            PetSpecies.XUANWU,
            PetSpecies.VERMILION_BIRD,
            PetSpecies.WHITE_CRANE,
            PetSpecies.INK_SNAKE,
            PetSpecies.INK_SPIDER
        )

        for (species in PetSpecies.entries) {
            for (stage in 0..4) {
                val frames = PixelPetSprites.framesFor(species, stage)
                if (species in extended) {
                    assertEquals("${species.id} stage $stage should have 3 frames", 3, frames.size)
                } else {
                    assertEquals("${species.id} stage $stage should have 2 frames", 2, frames.size)
                }
                for ((fIdx, frame) in frames.withIndex()) {
                    assertEquals("${species.id} s$stage f$fIdx row count", 16, frame.size)
                    for ((rIdx, row) in frame.withIndex()) {
                        assertEquals("${species.id} s$stage f$fIdx r$rIdx col count", 16, row.length)
                        for (ch in row) {
                            assertTrue("${species.id} invalid char '$ch'", ch in allowedChars)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun pixelCategoryIcons_all30Valid16x16AndUnique() {
        val icons = com.example.ui.components.PixelCategoryIcon.entries
        assertEquals(30, icons.size)
        val uniqueIds = icons.map { it.id }.toSet()
        assertEquals(30, uniqueIds.size)
        val allowed = setOf('.', '1', '2', '3')
        for (icon in icons) {
            assertEquals("${icon.id} row count", 16, icon.rows.size)
            for ((rIdx, row) in icon.rows.withIndex()) {
                assertEquals("${icon.id} row $rIdx length", 16, row.length)
                for (ch in row) {
                    assertTrue("${icon.id} invalid char '$ch'", ch in allowed)
                }
            }
        }
    }

    @Test
    fun driveSecurityHelpers_validatesIdsEscapesQueriesAndSanitizesPaths() {
        val helpers = com.example.drive.DriveSecurityHelpers

        assertEquals("a\\\\b\\'c", helpers.escapeQueryValue("a\\b'c"))
        assertTrue(helpers.isValidDriveId("1AbC_def-1234567890"))
        assertFalse(helpers.isValidDriveId("short"))
        assertFalse(helpers.isValidDriveId("bad/id?x=1"))
        assertFalse(helpers.isValidDriveId("id' or '1'='1"))

        assertEquals(
            "1AbC_def-1234567890",
            helpers.extractFolderId("1AbC_def-1234567890")
        )
        assertEquals(
            "1AbC_def-1234567890",
            helpers.extractFolderId("https://drive.google.com/drive/folders/1AbC_def-1234567890?usp=sharing")
        )
        assertEquals(
            "1AbC_def-1234567890",
            helpers.extractFolderId("https://drive.google.com/open?id=1AbC_def-1234567890")
        )
        assertNull(helpers.extractFolderId("https://example.com/not-a-folder"))

        assertEquals("evil.epub", helpers.sanitizeFileName("../../evil.epub"))
        assertEquals("sach_hay_2026.pdf", helpers.sanitizeFileName("dir\\sach:hay?2026.pdf"))
        assertFalse(helpers.sanitizeFileName("../../evil.epub").contains(".."))

        assertTrue(helpers.isSupportedBookFileName("book.epub", "application/octet-stream"))
        assertTrue(helpers.isSupportedBookFileName("doc.PDF", "application/octet-stream"))
        assertTrue(helpers.isSupportedBookFileName("manga.cbr", "application/octet-stream"))
        assertTrue(helpers.isSupportedBookFileName("comic.cbz", "application/octet-stream"))
        assertTrue(helpers.isSupportedBookFileName("note", "text/plain"))
        assertFalse(helpers.isSupportedBookFileName("malware.apk", "application/vnd.android.package-archive"))

        assertEquals("EPUB", helpers.formatLabelForFile("a.epub", ""))
        assertEquals("PDF", helpers.formatLabelForFile("a.pdf", ""))
        assertEquals("CBR", helpers.formatLabelForFile("a.cbr", ""))
        assertEquals("CBR", helpers.formatLabelForFile("a.cbz", ""))

        assertTrue(helpers.isTrustedGoogleThumbnailUrl("https://lh3.googleusercontent.com/drive-storage/abc123"))
        assertTrue(helpers.isTrustedGoogleThumbnailUrl("https://drive.google.com/thumbnail?id=123"))
        assertFalse(helpers.isTrustedGoogleThumbnailUrl("http://lh3.googleusercontent.com/insecure"))
        assertFalse(helpers.isTrustedGoogleThumbnailUrl("https://evil.example.com/steal-token"))
    }

    @Test
    fun quoteParser_parsesVietnameseJsonWithEscapesAndTags() {
        val sampleJson = """
            [
              {
                "id": "vn-book-0001",
                "quote": "Sách là \"đèn sáng\" bất diệt của trí tuệ.",
                "author": "Ngạn ngữ Nga",
                "language": "vi",
                "tags": ["deep", "inspiration"]
              },
              {
                "id": "vn-book-0002",
                "quote": "Đọc sách mỗi ngày giúp tâm hồn tĩnh lặng.",
                "author": "",
                "language": "vi",
                "tags": []
              }
            ]
        """.trimIndent()
        val items = com.example.quotes.QuoteParser.parseJson(sampleJson)
        assertEquals(2, items.size)
        assertEquals("vn-book-0001", items[0].id)
        assertEquals("Sách là \"đèn sáng\" bất diệt của trí tuệ.", items[0].quote)
        assertEquals("Ngạn ngữ Nga", items[0].author)
        assertEquals(listOf("deep", "inspiration"), items[0].tags)
        assertEquals("Khuyết danh", items[1].author)
    }

    @Test
    fun quoteSchedulerMath_handlesRotationIntervalsAndFixed7AmSchedule() {
        val math = com.example.quotes.QuoteSchedulerMath
        val utc = java.util.TimeZone.getTimeZone("UTC")
        val h = math.HOUR_MS

        assertEquals(listOf(8, 12, 16, 24), math.ALLOWED_INTERVALS_HOURS)
        assertEquals(24, math.normalizeIntervalHours(5))
        assertEquals(12, math.normalizeIntervalHours(12))

        // Rotation boundaries
        val base = 1_700_000_000_000L
        assertTrue(math.shouldRotateQuote(lastRotatedMs = 0L, nowMs = base, intervalHours = 24))
        assertFalse(math.shouldRotateQuote(lastRotatedMs = base, nowMs = base + 8 * h - 1, intervalHours = 8))
        assertTrue(math.shouldRotateQuote(lastRotatedMs = base, nowMs = base + 8 * h, intervalHours = 8))
        assertFalse(math.shouldRotateQuote(lastRotatedMs = base, nowMs = base + 15 * h, intervalHours = 16))
        assertTrue(math.shouldRotateQuote(lastRotatedMs = base, nowMs = base + 16 * h, intervalHours = 16))
        assertTrue(math.shouldRotateQuote(lastRotatedMs = base, nowMs = base + 24 * h, intervalHours = 24))

        // Fixed time: before 07:00 -> same day 07:00
        val calBefore = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 19, 6, 30, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val triggerSameDay = math.nextFixedTimeTriggerMs(calBefore.timeInMillis, 7, 0, utc)
        val outSameDay = java.util.Calendar.getInstance(utc).apply { timeInMillis = triggerSameDay }
        assertEquals(19, outSameDay.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(7, outSameDay.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, outSameDay.get(java.util.Calendar.MINUTE))

        // Fixed time: at/after 07:00 -> next day 07:00
        val calAfter = java.util.Calendar.getInstance(utc).apply {
            set(2026, java.util.Calendar.DECEMBER, 19, 7, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val triggerNextDay = math.nextFixedTimeTriggerMs(calAfter.timeInMillis, 7, 0, utc)
        val outNextDay = java.util.Calendar.getInstance(utc).apply { timeInMillis = triggerNextDay }
        assertEquals(20, outNextDay.get(java.util.Calendar.DAY_OF_MONTH))
        assertEquals(7, outNextDay.get(java.util.Calendar.HOUR_OF_DAY))
        assertEquals(0, outNextDay.get(java.util.Calendar.MINUTE))

        // Interval trigger skips cleanly to next period boundary
        assertEquals(base + 12 * h, math.nextIntervalTriggerMs(base, base + 3 * h, 12))
        assertEquals(base + 24 * h, math.nextIntervalTriggerMs(base, base + 12 * h, 12))

        assertEquals("07:00", math.formatTime(7, 0))
        assertEquals("21:05", math.formatTime(21, 5))
    }

    @Test
    fun readingSessionTimerGate_countsOnlyWhenVisibleResumedAndBookReady() {
        val gate = com.example.ui.ReadingSessionTimerGate()
        assertFalse(gate.canCount)

        // Screen visible & app resumed, but book not loaded yet -> do not count
        assertFalse(gate.setScreenVisible(true))
        assertFalse(gate.setAppResumed(true))

        // Book finishes loading -> now count
        assertTrue(gate.setBookReady(true))

        // App hidden / backgrounded / screen off -> stop immediately
        assertFalse(gate.setAppResumed(false))

        // App comes back to foreground while still on reader screen -> resume
        assertTrue(gate.setAppResumed(true))

        // User exits reader screen -> stop immediately
        assertFalse(gate.setScreenVisible(false))

        // Background lifecycle changes while outside reader screen never resume counting
        assertFalse(gate.setAppResumed(false))
        assertFalse(gate.setAppResumed(true))
    }

    @Test
    fun readerSwipeClassifier_mapsDirectionsAndIgnoresSmallJitter() {
        val prev = com.example.ui.screens.ReaderSwipeAction.PREV_PAGE
        val next = com.example.ui.screens.ReaderSwipeAction.NEXT_PAGE
        val none = com.example.ui.screens.ReaderSwipeAction.NONE

        // Small jitter ignored
        assertEquals(none, com.example.ui.screens.classifyReaderSwipe(10f, 15f, 40f))

        // Swipe right -> prev page
        assertEquals(prev, com.example.ui.screens.classifyReaderSwipe(120f, 20f, 40f))
        // Swipe top-to-bottom (down) -> prev page
        assertEquals(prev, com.example.ui.screens.classifyReaderSwipe(15f, 140f, 40f))

        // Swipe left -> next page
        assertEquals(next, com.example.ui.screens.classifyReaderSwipe(-120f, 10f, 40f))
        // Swipe bottom-to-top (up) -> next page
        assertEquals(next, com.example.ui.screens.classifyReaderSwipe(-15f, -140f, 40f))
    }
}
