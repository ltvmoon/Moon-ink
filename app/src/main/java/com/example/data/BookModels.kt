package com.example.data

enum class BookFormat {
    BUNDLED,
    EPUB,
    PDF,
    TXT,
    CBR
}

sealed interface ReaderBlock {
    data class Heading(val text: String, val level: Int = 1) : ReaderBlock
    data class Paragraph(val text: String) : ReaderBlock
    data class Quote(val text: String) : ReaderBlock
    data object Divider : ReaderBlock
}

data class BookChapter(
    val index: Int,
    val title: String,
    val blocks: List<ReaderBlock>
)

data class ReflowablePage(
    val globalIndex: Int,
    val chapterIndex: Int,
    val chapterTitle: String,
    val blocks: List<ReaderBlock>,
    val wordCount: Int
)

data class ParsedBookContent(
    val title: String,
    val author: String,
    val chapters: List<BookChapter>,
    val totalPdfPages: Int = 0
)
