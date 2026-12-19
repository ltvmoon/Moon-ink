package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BookCategoryCrossRef
import com.example.data.BookEntity
import com.example.data.BookIndexEntry
import com.example.data.BookRepository
import com.example.data.BookTitleJsonIndex
import com.example.data.CategoryEntity
import com.example.data.FolderEntity
import com.example.data.SupportLinkEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.ceil

enum class LibraryFilterTab {
    FOLDERS,
    CATEGORIES
}

data class PaginatedBooks<T>(
    val items: List<T>,
    val currentPage: Int,
    val totalPages: Int,
    val totalItems: Int
)

data class LibraryUiState(
    val books: List<BookEntity> = emptyList(),
    val pageItems: List<BookEntity> = emptyList(),
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val totalFilteredCount: Int = 0,
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolderId: String? = null,
    val categories: List<CategoryEntity> = emptyList(),
    val bookCategoryMap: Map<String, Set<String>> = emptyMap(),
    val categoryBookCountMap: Map<String, Int> = emptyMap(),
    val selectedCategoryId: String? = null,
    val activeFilterTab: LibraryFilterTab = LibraryFilterTab.FOLDERS,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val supportLinks: List<SupportLinkEntity> = emptyList(),
    val isImporting: Boolean = false,
    val message: String? = null
)

private data class CategorySlice(
    val categories: List<CategoryEntity>,
    val refs: List<BookCategoryCrossRef>,
    val selectedCategoryId: String?,
    val activeTab: LibraryFilterTab
)

private data class SearchSlice(
    val query: String,
    val isOpen: Boolean,
    val page: Int,
    val isImporting: Boolean,
    val message: String?
)

class LibraryViewModel(
    private val repository: BookRepository
) : ViewModel() {

    private val selectedFolderId = MutableStateFlow<String?>(null)
    private val selectedCategoryId = MutableStateFlow<String?>(null)
    private val activeFilterTab = MutableStateFlow(LibraryFilterTab.FOLDERS)
    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val currentPage = MutableStateFlow(0)
    private val isImporting = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)
    private val jsonIndexEntries = MutableStateFlow<List<BookIndexEntry>>(emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            jsonIndexEntries.value = repository.readTitleJsonIndex()
        }
        viewModelScope.launch {
            repository.allBooksFlow.collect { books ->
                jsonIndexEntries.value = BookTitleJsonIndex.fromBooks(books)
            }
        }
    }

    private val categorySliceFlow = combine(
        repository.categoriesFlow,
        repository.bookCategoryRefsFlow,
        selectedCategoryId,
        activeFilterTab
    ) { categories, refs, selCatId, tab ->
        CategorySlice(categories, refs, selCatId, tab)
    }

    private val searchSliceFlow = combine(
        searchQuery,
        isSearchActive,
        currentPage,
        isImporting,
        message
    ) { query, open, page, importing, msg ->
        SearchSlice(query, open, page, importing, msg)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(repository.allBooksFlow, repository.foldersFlow, repository.supportLinksFlow, selectedFolderId) { b, f, l, sf ->
            arrayOf(b, f, l, sf)
        },
        categorySliceFlow,
        searchSliceFlow,
        jsonIndexEntries
    ) { base, catSlice, searchSlice, index ->
        @Suppress("UNCHECKED_CAST")
        val allBooks = base[0] as List<BookEntity>
        @Suppress("UNCHECKED_CAST")
        val folders = base[1] as List<FolderEntity>
        @Suppress("UNCHECKED_CAST")
        val links = base[2] as List<SupportLinkEntity>
        val folderId = base[3] as String?

        val validBookIds = allBooks.mapTo(HashSet()) { it.id }
        val bookCategoryMap = mutableMapOf<String, MutableSet<String>>()
        val categoryBookCountMap = mutableMapOf<String, Int>()
        for (ref in catSlice.refs) {
            if (ref.bookId in validBookIds) {
                bookCategoryMap.getOrPut(ref.bookId) { mutableSetOf() }.add(ref.categoryId)
                categoryBookCountMap[ref.categoryId] = (categoryBookCountMap[ref.categoryId] ?: 0) + 1
            }
        }

        val containerFiltered = when (catSlice.activeTab) {
            LibraryFilterTab.FOLDERS -> {
                if (folderId == null) allBooks else allBooks.filter { it.folderId == folderId }
            }
            LibraryFilterTab.CATEGORIES -> {
                val catId = catSlice.selectedCategoryId
                if (catId == null) allBooks else allBooks.filter { book ->
                    catId in (bookCategoryMap[book.id] ?: emptySet())
                }
            }
        }

        val matchingIds = if (searchSlice.query.isBlank()) {
            null
        } else {
            BookTitleJsonIndex.filterMatchingIds(
                if (index.isNotEmpty()) index else BookTitleJsonIndex.fromBooks(allBooks),
                searchSlice.query
            )
        }

        val filtered = if (matchingIds == null) {
            containerFiltered
        } else {
            containerFiltered.filter { it.id in matchingIds }
        }

        val paged = paginateBooks(filtered, searchSlice.page, BOOKS_PER_PAGE)

        LibraryUiState(
            books = allBooks,
            pageItems = paged.items,
            currentPage = paged.currentPage,
            totalPages = paged.totalPages,
            totalFilteredCount = paged.totalItems,
            folders = folders,
            selectedFolderId = folderId,
            categories = catSlice.categories,
            bookCategoryMap = bookCategoryMap,
            categoryBookCountMap = categoryBookCountMap,
            selectedCategoryId = catSlice.selectedCategoryId,
            activeFilterTab = catSlice.activeTab,
            searchQuery = searchSlice.query,
            isSearchActive = searchSlice.isOpen,
            supportLinks = links,
            isImporting = searchSlice.isImporting,
            message = searchSlice.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    fun toggleSearch() {
        val next = !isSearchActive.value
        isSearchActive.value = next
        if (!next) {
            searchQuery.value = ""
            currentPage.value = 0
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        currentPage.value = 0
    }

    fun setFilterTab(tab: LibraryFilterTab) {
        activeFilterTab.value = tab
        currentPage.value = 0
    }

    fun selectFolder(folderId: String?) {
        selectedFolderId.value = folderId
        activeFilterTab.value = LibraryFilterTab.FOLDERS
        currentPage.value = 0
    }

    fun selectCategory(categoryId: String?) {
        selectedCategoryId.value = categoryId
        activeFilterTab.value = LibraryFilterTab.CATEGORIES
        currentPage.value = 0
    }

    fun createCategory(name: String, iconId: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createCategory(name, iconId)
            message.value = "Đã tạo danh mục: ${name.trim()}"
        }
    }

    fun updateCategory(category: CategoryEntity, newName: String, newIconId: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            repository.updateCategory(category, newName, newIconId)
            message.value = "Đã cập nhật danh mục: ${newName.trim()}"
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category.id)
            if (selectedCategoryId.value == category.id) {
                selectedCategoryId.value = null
            }
            message.value = "Đã xóa danh mục: ${category.name}"
        }
    }

    fun toggleBookCategory(bookId: String, categoryId: String, assigned: Boolean) {
        viewModelScope.launch {
            repository.toggleBookCategory(bookId, categoryId, assigned)
        }
    }

    fun goToPage(page: Int) {
        currentPage.value = page.coerceAtLeast(0)
    }

    fun importDocument(uri: Uri) {
        viewModelScope.launch {
            isImporting.value = true
            runCatching {
                repository.importBook(uri)
            }.onSuccess { book ->
                message.value = "Đã nhập: ${book.title}"
            }.onFailure { err ->
                message.value = "Lỗi nhập sách: ${err.message ?: "Không xác định"}"
            }
            isImporting.value = false
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch {
            repository.deleteBook(book)
            message.value = "Đã xóa: ${book.title}"
        }
    }

    fun createFolder(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val folder = repository.createFolder(name)
            selectedFolderId.value = folder.id
            activeFilterTab.value = LibraryFilterTab.FOLDERS
            currentPage.value = 0
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
            if (selectedFolderId.value == folderId) {
                selectedFolderId.value = null
            }
        }
    }

    fun moveBookToFolder(bookId: String, folderId: String?) {
        viewModelScope.launch {
            repository.moveBookToFolder(bookId, folderId)
            message.value = "Đã cập nhật thư mục"
        }
    }

    fun addSupportLink(label: String, url: String, platform: String) {
        if (label.isBlank() || url.isBlank()) return
        viewModelScope.launch {
            repository.addSupportLink(label, url, platform)
        }
    }

    fun deleteSupportLink(id: String) {
        viewModelScope.launch {
            repository.deleteSupportLink(id)
        }
    }

    fun clearMessage() {
        message.value = null
    }

    companion object {
        const val BOOKS_PER_PAGE = 10

        fun <T> paginateBooks(
            books: List<T>,
            page: Int,
            pageSize: Int = BOOKS_PER_PAGE
        ): PaginatedBooks<T> {
            val safeSize = pageSize.coerceAtLeast(1)
            if (books.isEmpty()) {
                return PaginatedBooks(
                    items = emptyList(),
                    currentPage = 0,
                    totalPages = 1,
                    totalItems = 0
                )
            }
            val totalPages = ceil(books.size.toDouble() / safeSize.toDouble()).toInt().coerceAtLeast(1)
            val safePage = page.coerceIn(0, totalPages - 1)
            val from = safePage * safeSize
            val to = (from + safeSize).coerceAtMost(books.size)
            return PaginatedBooks(
                items = books.subList(from, to),
                currentPage = safePage,
                totalPages = totalPages,
                totalItems = books.size
            )
        }

        fun factory(repository: BookRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return LibraryViewModel(repository) as T
                }
            }
    }
}
