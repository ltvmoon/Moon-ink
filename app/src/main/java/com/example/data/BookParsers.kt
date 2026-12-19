package com.example.data

import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipFile

object BookParsers {

    suspend fun importDocument(context: Context, uri: Uri): BookEntity = withContext(Dispatchers.IO) {
        val displayName = queryDisplayName(context, uri) ?: "Sach_moi_${System.currentTimeMillis()}"
        val format = detectBookFormat(displayName)
        val bookId = "book_${UUID.randomUUID().toString().take(12)}"
        val booksDir = File(context.filesDir, "imported_books").apply { mkdirs() }
        val targetFile = File(booksDir, "$bookId.${format.name.lowercase()}")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Không thể mở tệp đã chọn.")

        val titleFromFile = displayName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifBlank { "Sách chưa đặt tên" }
        return@withContext importLocalFileInternal(context, targetFile, titleFromFile, format, bookId, null, null)
    }

    suspend fun importLocalFile(
        context: Context,
        sourceFile: File,
        originalFileName: String,
        driveFileId: String? = null,
        fallbackCoverFile: File? = null
    ): BookEntity = withContext(Dispatchers.IO) {
        val format = detectBookFormat(originalFileName)
        val bookId = "book_${UUID.randomUUID().toString().take(12)}"
        val booksDir = File(context.filesDir, "imported_books").apply { mkdirs() }
        val targetFile = File(booksDir, "$bookId.${format.name.lowercase()}")
        sourceFile.copyTo(targetFile, overwrite = true)

        val titleFromFile = originalFileName.substringBeforeLast('.').replace('_', ' ').trim()
            .ifBlank { "Sách Google Drive" }
        importLocalFileInternal(context, targetFile, titleFromFile, format, bookId, driveFileId, fallbackCoverFile)
    }

    private fun detectBookFormat(fileName: String): BookFormat {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "epub" -> BookFormat.EPUB
            "pdf" -> BookFormat.PDF
            "cbr", "cbz" -> BookFormat.CBR
            else -> BookFormat.TXT
        }
    }

    private fun importLocalFileInternal(
        context: Context,
        targetFile: File,
        titleFromFile: String,
        format: BookFormat,
        bookId: String,
        driveFileId: String?,
        fallbackCoverFile: File?
    ): BookEntity {
        var title = titleFromFile
        var author = "Chưa rõ tác giả"
        var totalPages = 1
        var coverPath: String? = null

        val coversDir = File(context.filesDir, "book_covers").apply { mkdirs() }
        val coverTarget = File(coversDir, "$bookId.jpg")

        when (format) {
            BookFormat.PDF -> {
                val pfd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd.use {
                    PdfRenderer(it).use { renderer ->
                        totalPages = renderer.pageCount.coerceAtLeast(1)
                        if (renderer.pageCount > 0) {
                            coverPath = savePdfFirstPageCover(renderer, coverTarget)
                        }
                    }
                }
            }
            BookFormat.EPUB -> {
                val parsed = parseEpub(targetFile, titleFromFile)
                title = parsed.title
                author = parsed.author
                totalPages = parsed.chapters.sumOf { ch ->
                    ch.blocks.sumOf { countBlockWords(it) }
                }.let { (it / 220).coerceAtLeast(1) }
                coverPath = saveEpubCover(targetFile, coverTarget)
            }
            BookFormat.CBR -> {
                val pages = listComicImageEntries(targetFile)
                if (pages.isNotEmpty()) {
                    totalPages = pages.size
                    author = "Truyện tranh CBR/CBZ"
                    coverPath = saveComicFirstPageCover(targetFile, pages.first(), coverTarget)
                } else {
                    totalPages = 1
                    author = "Truyện tranh CBR"
                }
            }
            BookFormat.TXT, BookFormat.BUNDLED -> {
                val parsed = parseTxt(targetFile, titleFromFile)
                title = parsed.title
                author = parsed.author
                totalPages = parsed.chapters.sumOf { ch ->
                    ch.blocks.sumOf { countBlockWords(it) }
                }.let { (it / 220).coerceAtLeast(1) }
            }
        }

        if (coverPath == null && fallbackCoverFile != null && fallbackCoverFile.exists() && fallbackCoverFile.length() > 0L) {
            runCatching {
                fallbackCoverFile.copyTo(coverTarget, overwrite = true)
                coverPath = coverTarget.absolutePath
            }
        }

        return BookEntity(
            id = bookId,
            title = title,
            author = author,
            format = format,
            sourcePath = targetFile.absolutePath,
            coverPath = coverPath,
            currentPage = 0,
            totalPages = totalPages,
            currentChapterIndex = 0,
            progressFraction = 0f,
            lastReadAt = 0L,
            addedAt = System.currentTimeMillis(),
            isBundled = false,
            driveFileId = driveFileId
        )
    }

    suspend fun loadBookContent(book: BookEntity): ParsedBookContent = withContext(Dispatchers.IO) {
        if (book.isBundled || book.format == BookFormat.BUNDLED) {
            return@withContext BundledLibrary.loadContent(book.id)
                ?: ParsedBookContent(book.title, book.author, emptyList())
        }
        val file = File(book.sourcePath)
        if (!file.exists()) {
            return@withContext ParsedBookContent(
                title = book.title,
                author = book.author,
                chapters = listOf(
                    BookChapter(
                        index = 0,
                        title = "Lỗi tệp",
                        blocks = listOf(ReaderBlock.Paragraph("Không tìm thấy tệp gốc trên thiết bị."))
                    )
                )
            )
        }
        when (book.format) {
            BookFormat.EPUB -> parseEpub(file, book.title)
            BookFormat.TXT -> parseTxt(file, book.title)
            BookFormat.PDF -> {
                val pageCount = runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { it.pageCount.coerceAtLeast(1) }
                    }
                }.getOrDefault(1)
                ParsedBookContent(
                    title = book.title,
                    author = book.author,
                    chapters = emptyList(),
                    totalPdfPages = pageCount
                )
            }
            BookFormat.CBR -> {
                val pages = listComicImageEntries(file)
                if (pages.isNotEmpty()) {
                    ParsedBookContent(
                        title = book.title,
                        author = book.author,
                        chapters = emptyList(),
                        totalPdfPages = pages.size
                    )
                } else {
                    ParsedBookContent(
                        title = book.title,
                        author = book.author,
                        chapters = listOf(
                            BookChapter(
                                index = 0,
                                title = book.title,
                                blocks = listOf(
                                    ReaderBlock.Paragraph(
                                        "Tệp CBR này sử dụng định dạng nén RAR. Hãy chuyển sang CBZ, PDF hoặc EPUB để đọc trực tiếp từng trang trên Moon-Ink."
                                    )
                                )
                            )
                        )
                    )
                }
            }
            BookFormat.BUNDLED -> BundledLibrary.loadContent(book.id)
                ?: ParsedBookContent(book.title, book.author, emptyList())
        }
    }

    fun listComicImageEntries(file: File): List<String> = runCatching {
        ZipFile(file).use { zip ->
            zip.entries().asSequence()
                .filter { entry ->
                    !entry.isDirectory && isSupportedImageEntry(entry.name)
                }
                .map { it.name }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
                .toList()
        }
    }.getOrDefault(emptyList())

    fun renderComicPage(file: File, pageIndex: Int, maxDim: Int = 1400): Bitmap? = runCatching {
        val entries = listComicImageEntries(file)
        val entryName = entries.getOrNull(pageIndex) ?: return@runCatching null
        ZipFile(file).use { zip ->
            val entry = zip.getEntry(entryName) ?: return@runCatching null
            val bytes = zip.getInputStream(entry).use { readBoundedBytes(it, MAX_COVER_OR_PAGE_BYTES) }
                ?: return@runCatching null
            decodeSampledBitmap(bytes, maxDim)
        }
    }.getOrNull()

    private fun isSupportedImageEntry(name: String): Boolean {
        val lower = name.lowercase()
        return !lower.contains("__macosx") &&
            (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))
    }

    private fun savePdfFirstPageCover(renderer: PdfRenderer, target: File): String? = runCatching {
        renderer.openPage(0).use { page ->
            val targetW = 420
            val ratio = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.35f
            val targetH = (targetW * ratio).toInt().coerceIn(320, 720)
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(AndroidColor.rgb(232, 230, 225))
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            saveBitmapAsJpeg(bmp, target)
            bmp.recycle()
            target.absolutePath
        }
    }.getOrNull()

    private fun saveComicFirstPageCover(file: File, firstEntryName: String, target: File): String? = runCatching {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry(firstEntryName) ?: return@runCatching null
            val bytes = zip.getInputStream(entry).use { readBoundedBytes(it, MAX_COVER_OR_PAGE_BYTES) }
                ?: return@runCatching null
            val bmp = decodeSampledBitmap(bytes, 560) ?: return@runCatching null
            saveBitmapAsJpeg(bmp, target)
            bmp.recycle()
            target.absolutePath
        }
    }.getOrNull()

    private fun saveEpubCover(file: File, target: File): String? = runCatching {
        ZipFile(file).use { zip ->
            val containerEntry = zip.getEntry("META-INF/container.xml")
            val opfPath = containerEntry?.let { entry ->
                zip.getInputStream(entry).use { parseContainerOpfPath(it.readBytes()) }
            }
            var coverCandidate: String? = null
            if (opfPath != null) {
                val opfEntry = zip.getEntry(opfPath)
                if (opfEntry != null) {
                    val opfDir = opfPath.substringBeforeLast('/', "")
                    coverCandidate = zip.getInputStream(opfEntry).use { parseOpfCoverPath(it.readBytes(), opfDir) }
                }
            }
            val finalEntry = coverCandidate?.let { path ->
                zip.getEntry(path) ?: zip.getEntry(path.removePrefix("./"))
            } ?: zip.entries().asSequence()
                .filter { !it.isDirectory && isSupportedImageEntry(it.name) && it.name.contains("cover", ignoreCase = true) }
                .minByOrNull { it.name.length }
            ?: zip.entries().asSequence()
                .filter { !it.isDirectory && isSupportedImageEntry(it.name) }
                .sortedBy { it.name }
                .firstOrNull()

            if (finalEntry == null) return@runCatching null
            val bytes = zip.getInputStream(finalEntry).use { readBoundedBytes(it, MAX_COVER_OR_PAGE_BYTES) }
                ?: return@runCatching null
            val bmp = decodeSampledBitmap(bytes, 560) ?: return@runCatching null
            saveBitmapAsJpeg(bmp, target)
            bmp.recycle()
            target.absolutePath
        }
    }.getOrNull()

    private fun parseOpfCoverPath(bytes: ByteArray, opfDir: String): String? {
        var coverMetaId: String? = null
        var coverPropPath: String? = null
        val imageManifest = mutableMapOf<String, String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(bytes.inputStream(), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "meta" -> {
                            val name = parser.getAttributeValue(null, "name")
                            val content = parser.getAttributeValue(null, "content")
                            if (name.equals("cover", ignoreCase = true) && !content.isNullOrBlank()) {
                                coverMetaId = content
                            }
                        }
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                            val props = parser.getAttributeValue(null, "properties").orEmpty()
                            if (href.isNotBlank() && (mediaType.startsWith("image/") || isSupportedImageEntry(href))) {
                                val resolved = if (opfDir.isEmpty()) href else "$opfDir/$href"
                                if (props.contains("cover-image", ignoreCase = true)) {
                                    coverPropPath = resolved
                                }
                                if (id.isNotBlank()) imageManifest[id] = resolved
                            }
                        }
                    }
                }
                event = parser.next()
            }
        }
        return coverPropPath
            ?: coverMetaId?.let { imageManifest[it] }
            ?: imageManifest.entries.firstOrNull { (id, href) ->
                id.contains("cover", ignoreCase = true) || href.contains("cover", ignoreCase = true)
            }?.value
    }

    private fun readBoundedBytes(input: java.io.InputStream, maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val rawW = opts.outWidth
        val rawH = opts.outHeight
        if (rawW <= 0 || rawH <= 0) return null
        var sample = 1
        while (rawW / sample > maxDim * 2 || rawH / sample > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        val largest = maxOf(decoded.width, decoded.height)
        if (largest <= maxDim) return decoded
        val scale = maxDim.toFloat() / largest.toFloat()
        val scaledW = (decoded.width * scale).toInt().coerceAtLeast(1)
        val scaledH = (decoded.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(decoded, scaledW, scaledH, true)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun saveBitmapAsJpeg(bmp: Bitmap, target: File) {
        target.parentFile?.mkdirs()
        FileOutputStream(target).use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }
    }

    private const val MAX_COVER_OR_PAGE_BYTES = 12 * 1024 * 1024

    private fun parseTxt(file: File, fallbackTitle: String): ParsedBookContent {
        val chapters = mutableListOf<BookChapter>()
        val currentBlocks = mutableListOf<ReaderBlock>()
        var currentTitle = "Nội dung"
        var chapterIndex = 0

        val chapterHeadingRegex = Regex(
            "^(chương|chuong|chapter|phần|phan|part)\\s+[0-9ivxlcdm]+.*$",
            RegexOption.IGNORE_CASE
        )

        BufferedReader(InputStreamReader(file.inputStream(), StandardCharsets.UTF_8)).use { reader ->
            val paragraphBuf = StringBuilder()

            fun flushParagraph() {
                val text = paragraphBuf.toString().trim()
                paragraphBuf.clear()
                if (text.isEmpty()) return
                if (text.length < 90 && chapterHeadingRegex.matches(text)) {
                    if (currentBlocks.isNotEmpty()) {
                        chapters.add(BookChapter(chapterIndex++, currentTitle, currentBlocks.toList()))
                        currentBlocks.clear()
                    }
                    currentTitle = text
                    currentBlocks.add(ReaderBlock.Heading(text))
                } else {
                    currentBlocks.add(ReaderBlock.Paragraph(text))
                }
            }

            reader.forEachLine { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty()) {
                    flushParagraph()
                } else if (trimmed == "***" || trimmed == "---") {
                    flushParagraph()
                    currentBlocks.add(ReaderBlock.Divider)
                } else {
                    if (paragraphBuf.isNotEmpty()) paragraphBuf.append(' ')
                    paragraphBuf.append(trimmed)
                }
            }
            flushParagraph()
        }

        if (currentBlocks.isNotEmpty()) {
            chapters.add(BookChapter(chapterIndex, currentTitle, currentBlocks.toList()))
        }
        if (chapters.isEmpty()) {
            chapters.add(
                BookChapter(
                    0,
                    fallbackTitle,
                    listOf(ReaderBlock.Paragraph("Tệp văn bản trống."))
                )
            )
        }
        return ParsedBookContent(
            title = fallbackTitle,
            author = "Văn bản TXT",
            chapters = chapters
        )
    }

    private fun parseEpub(file: File, fallbackTitle: String): ParsedBookContent {
        var title = fallbackTitle
        var author = "Sách EPUB"
        val chapters = mutableListOf<BookChapter>()

        runCatching {
            ZipFile(file).use { zip ->
                // 1. Parse container.xml -> OPF path
                val containerEntry = zip.getEntry("META-INF/container.xml")
                val opfPath = containerEntry?.let { entry ->
                    zip.getInputStream(entry).use { parseContainerOpfPath(it.readBytes()) }
                }

                val spineEntries = mutableListOf<String>()
                if (opfPath != null) {
                    val opfEntry = zip.getEntry(opfPath)
                    if (opfEntry != null) {
                        val opfDir = opfPath.substringBeforeLast('/', "")
                        val meta = zip.getInputStream(opfEntry).use { parseOpf(it.readBytes(), opfDir) }
                        if (meta.title.isNotBlank()) title = meta.title
                        if (meta.author.isNotBlank()) author = meta.author
                        spineEntries.addAll(meta.spinePaths)
                    }
                }

                if (spineEntries.isEmpty()) {
                    zip.entries().asSequence()
                        .filter { !it.isDirectory && (it.name.endsWith(".xhtml", true) || it.name.endsWith(".html", true)) }
                        .sortedBy { it.name }
                        .forEach { spineEntries.add(it.name) }
                }

                spineEntries.forEachIndexed { idx, entryPath ->
                    val entry = zip.getEntry(entryPath) ?: return@forEachIndexed
                    val html = zip.getInputStream(entry).bufferedReader(StandardCharsets.UTF_8).readText()
                    val blocks = extractBlocksFromHtml(html)
                    if (blocks.isNotEmpty()) {
                        val chapterTitle = (blocks.firstOrNull { it is ReaderBlock.Heading } as? ReaderBlock.Heading)?.text
                            ?: "Chương ${idx + 1}"
                        chapters.add(BookChapter(chapters.size, chapterTitle, blocks))
                    }
                }
            }
        }

        if (chapters.isEmpty()) {
            chapters.add(
                BookChapter(
                    0,
                    title,
                    listOf(ReaderBlock.Paragraph("Không thể trích xuất nội dung văn bản từ tệp EPUB này."))
                )
            )
        }
        return ParsedBookContent(title = title, author = author, chapters = chapters)
    }

    private data class OpfMetadata(
        val title: String,
        val author: String,
        val spinePaths: List<String>
    )

    private fun parseContainerOpfPath(bytes: ByteArray): String? {
        return runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                    val path = parser.getAttributeValue(null, "full-path")
                    if (!path.isNullOrBlank()) return path
                }
                event = parser.next()
            }
            null
        }.getOrNull()
    }

    private fun parseOpf(bytes: ByteArray, opfDir: String): OpfMetadata {
        var title = ""
        var author = ""
        val manifest = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            parser.setInput(bytes.inputStream(), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> if (title.isBlank()) title = parser.nextText().trim()
                        "creator" -> if (author.isBlank()) author = parser.nextText().trim()
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id")
                            val href = parser.getAttributeValue(null, "href")
                            val mediaType = parser.getAttributeValue(null, "media-type").orEmpty()
                            if (!id.isNullOrBlank() && !href.isNullOrBlank() &&
                                (mediaType.contains("html") || href.endsWith(".xhtml", true) || href.endsWith(".html", true))
                            ) {
                                val resolved = if (opfDir.isEmpty()) href else "$opfDir/$href"
                                manifest[id] = resolved
                            }
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref")
                            if (!idref.isNullOrBlank()) spineIds.add(idref)
                        }
                    }
                }
                event = parser.next()
            }
        }
        val spinePaths = spineIds.mapNotNull { manifest[it] }
        return OpfMetadata(title, author, spinePaths)
    }

    private fun extractBlocksFromHtml(html: String): List<ReaderBlock> {
        val blocks = mutableListOf<ReaderBlock>()
        val cleaned = html
            .replace(Regex("(?is)<head[^>]*>.*?</head>"), " ")
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")

        val tagRegex = Regex("(?is)<(h[1-3]|p|blockquote|li)[^>]*>(.*?)</\\1>")
        val matches = tagRegex.findAll(cleaned)
        for (m in matches) {
            val tag = m.groupValues[1].lowercase()
            val inner = stripHtmlTags(m.groupValues[2]).trim()
            if (inner.isBlank()) continue
            when {
                tag.startsWith("h") -> blocks.add(ReaderBlock.Heading(inner, level = tag.drop(1).toIntOrNull() ?: 1))
                tag == "blockquote" -> blocks.add(ReaderBlock.Quote(inner))
                else -> blocks.add(ReaderBlock.Paragraph(inner))
            }
        }

        if (blocks.isEmpty()) {
            val fallback = stripHtmlTags(cleaned).trim()
            if (fallback.isNotBlank()) {
                fallback.split(Regex("\\n\\s*\\n")).forEach { chunk ->
                    val t = chunk.trim()
                    if (t.isNotEmpty()) blocks.add(ReaderBlock.Paragraph(t))
                }
            }
        }
        return blocks
    }

    private fun stripHtmlTags(text: String): String =
        text.replace(Regex("(?is)<br\\s*/?>"), "\n")
            .replace(Regex("(?is)<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("[ \\t\\r]+"), " ")

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        } catch (_: Exception) {
            null
        } finally {
            cursor?.close()
        }
    }

    fun countBlockWords(block: ReaderBlock): Int = when (block) {
        is ReaderBlock.Heading -> countWords(block.text)
        is ReaderBlock.Paragraph -> countWords(block.text)
        is ReaderBlock.Quote -> countWords(block.text)
        ReaderBlock.Divider -> 0
    }

    fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
}
