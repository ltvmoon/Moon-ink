package com.example.reader

import com.example.data.BookChapter
import com.example.data.BookParsers
import com.example.data.ReaderBlock
import com.example.data.ReflowablePage
import kotlin.math.ceil

/**
 * Pure discrete reflow pagination — breaks chapters into fixed screen pages
 * based on font size, line height multiplier, and available viewport dimensions.
 * Never scrolls vertically inside book content.
 */
object TextPaginator {

    fun paginate(
        chapters: List<BookChapter>,
        contentWidthDp: Float,
        contentHeightDp: Float,
        fontSizeSp: Float,
        lineHeightMult: Float
    ): List<ReflowablePage> {
        if (chapters.isEmpty()) return emptyList()

        val safeWidth = contentWidthDp.coerceAtLeast(180f)
        val safeHeight = contentHeightDp.coerceAtLeast(240f)
        val safeFont = fontSizeSp.coerceIn(13f, 30f)
        val lineHeightDp = (safeFont * lineHeightMult).coerceAtLeast(18f)

        val charsPerLine = (safeWidth / (safeFont * 0.51f)).toInt().coerceIn(22, 90)
        val maxLinesPerPage = (safeHeight / lineHeightDp).toInt().coerceIn(8, 46)

        val pages = mutableListOf<ReflowablePage>()

        for (chapter in chapters) {
            val currentBlocks = mutableListOf<ReaderBlock>()
            var usedLines = 0
            var currentWords = 0

            fun flushPage() {
                if (currentBlocks.isEmpty()) return
                pages.add(
                    ReflowablePage(
                        globalIndex = pages.size,
                        chapterIndex = chapter.index,
                        chapterTitle = chapter.title,
                        blocks = currentBlocks.toList(),
                        wordCount = currentWords
                    )
                )
                currentBlocks.clear()
                usedLines = 0
                currentWords = 0
            }

            for (block in chapter.blocks) {
                val blockLines = estimateLines(block, charsPerLine)
                val isOversizedParagraph = block is ReaderBlock.Paragraph && blockLines > maxLinesPerPage

                if (isOversizedParagraph) {
                    val sentences = splitIntoChunks((block as ReaderBlock.Paragraph).text, charsPerLine, (maxLinesPerPage - 2).coerceAtLeast(4))
                    for (chunk in sentences) {
                        val chunkBlock = ReaderBlock.Paragraph(chunk)
                        val chunkLines = estimateLines(chunkBlock, charsPerLine)
                        if (usedLines > 0 && usedLines + chunkLines > maxLinesPerPage) {
                            flushPage()
                        }
                        currentBlocks.add(chunkBlock)
                        usedLines += chunkLines
                        currentWords += BookParsers.countWords(chunk)
                    }
                    continue
                }

                if (usedLines > 0 && usedLines + blockLines > maxLinesPerPage) {
                    flushPage()
                }
                currentBlocks.add(block)
                usedLines += blockLines
                currentWords += BookParsers.countBlockWords(block)
            }
            flushPage()
        }

        return pages
    }

    private fun estimateLines(block: ReaderBlock, charsPerLine: Int): Int = when (block) {
        is ReaderBlock.Heading -> {
            val headingChars = (charsPerLine * 0.78f).toInt().coerceAtLeast(16)
            ceil(block.text.length.toFloat() / headingChars.toFloat()).toInt().coerceAtLeast(1) + 1
        }
        is ReaderBlock.Paragraph -> {
            ceil(block.text.length.toFloat() / charsPerLine.toFloat()).toInt().coerceAtLeast(1) + 1
        }
        is ReaderBlock.Quote -> {
            val quoteChars = (charsPerLine * 0.88f).toInt().coerceAtLeast(18)
            ceil(block.text.length.toFloat() / quoteChars.toFloat()).toInt().coerceAtLeast(1) + 1
        }
        ReaderBlock.Divider -> 2
    }

    private fun splitIntoChunks(text: String, charsPerLine: Int, targetLines: Int): List<String> {
        val targetChars = (charsPerLine * targetLines).coerceAtLeast(120)
        val sentences = text.split(Regex("(?<=[.!?…])\\s+")).filter { it.isNotBlank() }
        if (sentences.size <= 1) {
            return text.chunked(targetChars)
        }
        val chunks = mutableListOf<String>()
        val buf = StringBuilder()
        for (sentence in sentences) {
            if (buf.isNotEmpty() && buf.length + sentence.length + 1 > targetChars) {
                chunks.add(buf.toString().trim())
                buf.clear()
            }
            if (buf.isNotEmpty()) buf.append(' ')
            buf.append(sentence)
        }
        if (buf.isNotEmpty()) chunks.add(buf.toString().trim())
        return chunks
    }
}
