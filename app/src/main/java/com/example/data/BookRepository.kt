package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class BookRepository(
    private val context: Context,
    private val database: BookDatabase
) {
    private val dao = database.bookDao()
    private val indexFile = File(context.filesDir, "book_titles_index.json")

    val allBooksFlow: Flow<List<BookEntity>> = dao.observeAllBooks()
    val foldersFlow: Flow<List<FolderEntity>> = dao.observeFolders()
    val supportLinksFlow: Flow<List<SupportLinkEntity>> = dao.observeSupportLinks()
    val readingDaysFlow: Flow<List<ReadingDayEntity>> = dao.observeAllReadingDays()
    val activePetFlow: Flow<ActivePetEntity?> = dao.observeActivePet()
    val maturedPetsFlow: Flow<List<MaturedPetEntity>> = dao.observeMaturedPets()
    val categoriesFlow: Flow<List<CategoryEntity>> = dao.observeCategories()
    val bookCategoryRefsFlow: Flow<List<BookCategoryCrossRef>> = dao.observeBookCategoryRefs()

    fun observeBook(bookId: String): Flow<BookEntity?> = dao.observeBookById(bookId)
    fun observeBookmarks(bookId: String): Flow<List<BookmarkEntity>> = dao.observeBookmarks(bookId)

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val existing = dao.getAllBooksOnce()
        if (existing.isEmpty()) {
            dao.upsertBooks(BundledLibrary.seedEntities())
        }
        val existingLinks = dao.observeSupportLinks().first()
        if (existingLinks.isEmpty()) {
            dao.upsertSupportLinks(BundledLibrary.defaultSupportLinks())
        } else {
            val legacyCoffee = existingLinks.filter {
                it.id == BundledLibrary.LEGACY_COFFEE_LINK_ID ||
                    it.url.contains("buymeacoffee.com", ignoreCase = true)
            }
            if (legacyCoffee.isNotEmpty()) {
                val earliestTs = legacyCoffee.minOf { it.createdAt }
                legacyCoffee.forEach { dao.deleteSupportLink(it.id) }
                dao.upsertSupportLink(BundledLibrary.paypalSupportLink(createdAt = earliestTs))
            }
        }
        if (dao.countCategories() == 0) {
            dao.upsertCategories(BundledLibrary.defaultCategories())
            dao.upsertBookCategoryRefs(BundledLibrary.defaultBookCategoryRefs())
        }
        syncTitleJsonIndex()
    }

    suspend fun syncTitleJsonIndex(): List<BookIndexEntry> = withContext(Dispatchers.IO) {
        val books = dao.getAllBooksOnce()
        val entries = BookTitleJsonIndex.fromBooks(books)
        runCatching {
            indexFile.writeText(BookTitleJsonIndex.toSafeJson(entries))
        }
        entries
    }

    suspend fun readTitleJsonIndex(): List<BookIndexEntry> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext syncTitleJsonIndex()
        val raw = runCatching { indexFile.readText() }.getOrDefault("")
        val parsed = BookTitleJsonIndex.parseSafeJson(raw)
        if (parsed.isEmpty()) syncTitleJsonIndex() else parsed
    }

    suspend fun importBook(uri: Uri): BookEntity = withContext(Dispatchers.IO) {
        val imported = BookParsers.importDocument(context, uri)
        dao.upsertBook(imported)
        syncTitleJsonIndex()
        imported
    }

    suspend fun importLocalFile(
        sourceFile: File,
        originalFileName: String,
        driveFileId: String? = null,
        fallbackCoverFile: File? = null
    ): BookEntity = withContext(Dispatchers.IO) {
        val imported = BookParsers.importLocalFile(
            context = context,
            sourceFile = sourceFile,
            originalFileName = originalFileName,
            driveFileId = driveFileId,
            fallbackCoverFile = fallbackCoverFile
        )
        dao.upsertBook(imported)
        syncTitleJsonIndex()
        imported
    }

    suspend fun updateBookCover(bookId: String, coverPath: String?) = withContext(Dispatchers.IO) {
        dao.updateCoverPath(bookId, coverPath)
    }

    suspend fun getBookById(bookId: String): BookEntity? = withContext(Dispatchers.IO) {
        dao.getBookById(bookId)
    }

    suspend fun loadBookContent(book: BookEntity): ParsedBookContent =
        BookParsers.loadBookContent(book)

    suspend fun saveProgress(
        bookId: String,
        pageIndex: Int,
        totalPages: Int,
        chapterIndex: Int
    ) = withContext(Dispatchers.IO) {
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = pageIndex.coerceIn(0, safeTotal - 1)
        val progress = if (safeTotal <= 1) 1f else (safePage.toFloat() / (safeTotal - 1).toFloat()).coerceIn(0f, 1f)
        dao.updateProgress(
            id = bookId,
            page = safePage,
            totalPages = safeTotal,
            chapterIndex = chapterIndex,
            progress = progress,
            lastReadAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteBook(book: BookEntity) = withContext(Dispatchers.IO) {
        if (!book.isBundled && book.sourcePath.isNotBlank()) {
            runCatching { File(book.sourcePath).delete() }
        }
        if (!book.coverPath.isNullOrBlank()) {
            runCatching { File(book.coverPath).delete() }
        }
        dao.deleteBookmarksForBook(book.id)
        dao.deleteCategoryRefsForBook(book.id)
        dao.deleteBookById(book.id)
        syncTitleJsonIndex()
    }

    suspend fun createFolder(name: String): FolderEntity = withContext(Dispatchers.IO) {
        val folder = FolderEntity(
            id = "fld_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            createdAt = System.currentTimeMillis()
        )
        dao.upsertFolder(folder)
        folder
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        dao.clearFolderFromBooks(folderId)
        dao.deleteFolderById(folderId)
    }

    suspend fun moveBookToFolder(bookId: String, folderId: String?) = withContext(Dispatchers.IO) {
        dao.moveBookToFolder(bookId, folderId)
    }

    suspend fun createCategory(name: String, iconId: String): CategoryEntity = withContext(Dispatchers.IO) {
        val category = CategoryEntity(
            id = "cat_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            iconId = iconId.trim().ifEmpty { "bow" },
            createdAt = System.currentTimeMillis()
        )
        dao.upsertCategory(category)
        category
    }

    suspend fun updateCategory(category: CategoryEntity, newName: String, newIconId: String) = withContext(Dispatchers.IO) {
        dao.upsertCategory(
            category.copy(
                name = newName.trim().ifEmpty { category.name },
                iconId = newIconId.trim().ifEmpty { category.iconId }
            )
        )
    }

    suspend fun deleteCategory(categoryId: String) = withContext(Dispatchers.IO) {
        dao.deleteBookRefsForCategory(categoryId)
        dao.deleteCategoryById(categoryId)
    }

    suspend fun toggleBookCategory(bookId: String, categoryId: String, assigned: Boolean) = withContext(Dispatchers.IO) {
        if (assigned) {
            dao.upsertBookCategoryRef(BookCategoryCrossRef(bookId, categoryId))
        } else {
            dao.deleteBookCategoryRef(bookId, categoryId)
        }
    }

    suspend fun toggleBookmark(
        bookId: String,
        pageIndex: Int,
        chapterTitle: String,
        snippet: String
    ): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.getBookmarkAt(bookId, pageIndex)
        if (existing != null) {
            dao.deleteBookmarkAt(bookId, pageIndex)
            false
        } else {
            dao.insertBookmark(
                BookmarkEntity(
                    bookId = bookId,
                    pageIndex = pageIndex,
                    chapterTitle = chapterTitle,
                    snippet = snippet.take(120)
                )
            )
            true
        }
    }

    suspend fun addSupportLink(label: String, url: String, platform: String) = withContext(Dispatchers.IO) {
        val normalizedUrl = url.trim().let {
            if (it.startsWith("http://", true) || it.startsWith("https://", true)) it else "https://$it"
        }
        dao.upsertSupportLink(
            SupportLinkEntity(
                id = "lnk_${UUID.randomUUID().toString().take(8)}",
                label = label.trim(),
                url = normalizedUrl,
                platform = platform.trim().ifEmpty { "Donate" }
            )
        )
    }

    suspend fun deleteSupportLink(id: String) = withContext(Dispatchers.IO) {
        dao.deleteSupportLink(id)
    }

    suspend fun getReadingDay(dateKey: String): ReadingDayEntity? = withContext(Dispatchers.IO) {
        dao.getReadingDay(dateKey)
    }

    suspend fun upsertReadingDay(day: ReadingDayEntity) = withContext(Dispatchers.IO) {
        dao.upsertReadingDay(day)
    }

    suspend fun getActivePetOnce(): ActivePetEntity? = withContext(Dispatchers.IO) {
        dao.getActivePetOnce()
    }

    suspend fun upsertActivePet(pet: ActivePetEntity) = withContext(Dispatchers.IO) {
        dao.upsertActivePet(pet)
    }

    suspend fun insertMaturedPet(pet: MaturedPetEntity) = withContext(Dispatchers.IO) {
        dao.insertMaturedPet(pet)
    }
}
