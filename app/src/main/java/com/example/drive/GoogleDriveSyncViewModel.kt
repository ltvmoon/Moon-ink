package com.example.drive

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BookEntity
import com.example.data.BookRepository
import com.example.data.BookTitleJsonIndex
import com.example.eink.EInkSettingsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

const val DRIVE_SCOPE_FILE = "https://www.googleapis.com/auth/drive.file"
const val DRIVE_SCOPE_READONLY = "https://www.googleapis.com/auth/drive.readonly"

data class DriveSyncUiState(
    val isConnected: Boolean = false,
    val accountEmail: String = "",
    val folderId: String = "",
    val folderName: String = "",
    val lastSyncMs: Long = 0L,
    val isBusy: Boolean = false,
    val activeTransferLabel: String? = null,
    val folders: List<DriveFolderItem> = emptyList(),
    val remoteBooks: List<DriveBookFile> = emptyList(),
    val localBooks: List<BookEntity> = emptyList(),
    val downloadedDriveIds: Set<String> = emptySet(),
    val normalizedLocalTitles: Set<String> = emptySet(),
    val thumbnailPaths: Map<String, String> = emptyMap(),
    val downloadingFileIds: Set<String> = emptySet(),
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    /** Books in the configured Drive folder that are NOT yet downloaded to the device. */
    val pendingRemoteBooks: List<DriveBookFile>
        get() = remoteBooks.filterNot { file ->
            file.id in downloadedDriveIds ||
                BookTitleJsonIndex.normalizeVietnamese(file.name.substringBeforeLast('.')) in normalizedLocalTitles
        }
}

val LocalGoogleDriveSyncViewModel = staticCompositionLocalOf<GoogleDriveSyncViewModel?> { null }

class GoogleDriveSyncViewModel(
    private val appContext: Context,
    private val repository: BookRepository,
    private val settingsStore: EInkSettingsStore,
    private val apiClient: GoogleDriveApiClient = GoogleDriveApiClient()
) : ViewModel() {

    // Short-lived OAuth access token kept strictly in memory only (never logged or persisted).
    @Volatile
    private var accessToken: String? = null

    private val _uiState = MutableStateFlow(DriveSyncUiState())
    val uiState: StateFlow<DriveSyncUiState> = _uiState.asStateFlow()

    private val thumbnailCacheDir = File(appContext.cacheDir, "drive_thumbnails")

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { prefs ->
                _uiState.update { current ->
                    current.copy(
                        accountEmail = prefs.driveAccountEmail,
                        folderId = prefs.driveFolderId,
                        folderName = prefs.driveFolderName,
                        lastSyncMs = prefs.driveLastSyncMs
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.allBooksFlow.collect { books ->
                val localOnly = books.filter { !it.isBundled }
                val driveIds = localOnly.mapNotNull { it.driveFileId?.takeIf(String::isNotBlank) }.toSet()
                val titleKeys = localOnly.map { BookTitleJsonIndex.normalizeVietnamese(it.title) }.toSet()
                _uiState.update {
                    it.copy(
                        localBooks = localOnly,
                        downloadedDriveIds = driveIds,
                        normalizedLocalTitles = titleKeys
                    )
                }
            }
        }
    }

    fun onAuthorized(token: String) {
        if (token.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Không nhận được mã truy cập Google Drive.") }
            return
        }
        accessToken = token
        _uiState.update {
            it.copy(
                isConnected = true,
                errorMessage = null,
                statusMessage = "Đã kết nối Google Drive."
            )
        }
        viewModelScope.launch {
            val email = runCatching { apiClient.fetchUserEmail(token) }.getOrNull()
            if (!email.isNullOrBlank()) {
                settingsStore.update { it.copy(driveAccountEmail = email) }
            }
            val currentFolderId = _uiState.value.folderId
            if (currentFolderId.isNotBlank()) {
                refreshRemoteBooksInternal(token, currentFolderId)
            }
        }
    }

    fun onAuthError(message: String) {
        _uiState.update {
            it.copy(
                isBusy = false,
                errorMessage = message.ifBlank { "Kết nối Google Drive thất bại." }
            )
        }
    }

    fun disconnect(clearSavedFolder: Boolean = false) {
        accessToken = null
        _uiState.update {
            it.copy(
                isConnected = false,
                folders = emptyList(),
                remoteBooks = emptyList(),
                activeTransferLabel = null,
                downloadingFileIds = emptySet(),
                statusMessage = "Đã ngắt kết nối Google Drive.",
                errorMessage = null
            )
        }
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    driveAccountEmail = "",
                    driveFolderId = if (clearSavedFolder) "" else it.driveFolderId,
                    driveFolderName = if (clearSavedFolder) "" else it.driveFolderName
                )
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun loadFolders() {
        val token = requireToken() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            apiClient.listFolders(token)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            folders = list,
                            statusMessage = if (list.isEmpty()) "Chưa có thư mục nào trên Drive." else null
                        )
                    }
                }
                .onFailure { err -> handleFailure(err) }
        }
    }

    fun selectFolder(folder: DriveFolderItem) {
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    driveFolderId = folder.id,
                    driveFolderName = folder.name
                )
            }
            _uiState.update {
                it.copy(
                    folderId = folder.id,
                    folderName = folder.name,
                    statusMessage = "Đã chọn thư mục: ${folder.name}",
                    errorMessage = null
                )
            }
            val token = accessToken
            if (token != null) {
                refreshRemoteBooksInternal(token, folder.id)
            }
        }
    }

    fun selectFolderByIdOrUrl(input: String, onSuccess: () -> Unit = {}) {
        val extractedId = DriveSecurityHelpers.extractFolderId(input)
        if (extractedId == null) {
            _uiState.update {
                it.copy(errorMessage = "ID hoặc liên kết thư mục Google Drive không hợp lệ.")
            }
            return
        }
        val token = requireToken() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            apiClient.getFolderMetadata(token, extractedId)
                .onSuccess { folder ->
                    settingsStore.update {
                        it.copy(
                            driveFolderId = folder.id,
                            driveFolderName = folder.name
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            folderId = folder.id,
                            folderName = folder.name,
                            statusMessage = "Đã liên kết thư mục: ${folder.name}"
                        )
                    }
                    refreshRemoteBooksInternal(token, folder.id)
                    onSuccess()
                }
                .onFailure { err -> handleFailure(err) }
        }
    }

    fun createAndSelectFolder(folderName: String, onSuccess: () -> Unit = {}) {
        val trimmed = folderName.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng nhập tên thư mục mới.") }
            return
        }
        val token = requireToken() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null, statusMessage = null) }
            apiClient.createFolder(token, trimmed)
                .onSuccess { folder ->
                    settingsStore.update {
                        it.copy(
                            driveFolderId = folder.id,
                            driveFolderName = folder.name
                        )
                    }
                    _uiState.update { current ->
                        current.copy(
                            isBusy = false,
                            folderId = folder.id,
                            folderName = folder.name,
                            folders = listOf(folder) + current.folders.filterNot { f -> f.id == folder.id },
                            remoteBooks = emptyList(),
                            statusMessage = "Đã tạo thư mục: ${folder.name}"
                        )
                    }
                    onSuccess()
                }
                .onFailure { err -> handleFailure(err) }
        }
    }

    fun refreshRemoteBooks() {
        val token = requireToken() ?: return
        val folderId = _uiState.value.folderId
        if (folderId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng chọn thư mục Google Drive trước.") }
            return
        }
        viewModelScope.launch {
            refreshRemoteBooksInternal(token, folderId)
        }
    }

    private suspend fun refreshRemoteBooksInternal(token: String, folderId: String) {
        _uiState.update { it.copy(isBusy = true, errorMessage = null) }
        apiClient.listBooksInFolder(token, folderId)
            .onSuccess { files ->
                val now = System.currentTimeMillis()
                settingsStore.update { it.copy(driveLastSyncMs = now) }
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        remoteBooks = files,
                        lastSyncMs = now
                    )
                }
                fetchThumbnailsForFiles(token, files)
            }
            .onFailure { err -> handleFailure(err) }
    }

    private fun fetchThumbnailsForFiles(token: String, files: List<DriveBookFile>) {
        viewModelScope.launch {
            for (file in files) {
                val url = file.thumbnailLink ?: continue
                if (_uiState.value.thumbnailPaths.containsKey(file.id)) continue
                val cached = apiClient.downloadThumbnailToFile(
                    accessToken = token,
                    fileId = file.id,
                    thumbnailUrl = url,
                    destinationDir = thumbnailCacheDir
                )
                if (cached != null) {
                    _uiState.update { current ->
                        current.copy(thumbnailPaths = current.thumbnailPaths + (file.id to cached.absolutePath))
                    }
                }
            }
        }
    }

    fun uploadLocalBook(book: BookEntity) {
        if (book.isBundled) {
            _uiState.update { it.copy(errorMessage = "Chỉ có thể tải lên sách do bạn thêm vào thư viện.") }
            return
        }
        val token = requireToken() ?: return
        val folderId = _uiState.value.folderId
        if (folderId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng chỉ định thư mục Google Drive trước khi tải lên.") }
            return
        }
        val localFile = File(book.sourcePath)
        if (!localFile.exists() || !localFile.isFile) {
            _uiState.update { it.copy(errorMessage = "Không tìm thấy tệp gốc của sách \"${book.title}\".") }
            return
        }

        val extension = if (book.format.name.equals("CBR", true)) {
            "cbr"
        } else {
            book.format.name.lowercase()
        }
        val remoteFileName = DriveSecurityHelpers.sanitizeFileName(
            if (book.title.endsWith(".$extension", ignoreCase = true)) {
                book.title
            } else {
                "${book.title}.$extension"
            }
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    activeTransferLabel = "Đang tải lên: ${book.title}",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            apiClient.uploadBook(
                accessToken = token,
                folderId = folderId,
                localFile = localFile,
                remoteFileName = remoteFileName
            ).onSuccess { uploaded ->
                val now = System.currentTimeMillis()
                settingsStore.update { it.copy(driveLastSyncMs = now) }
                _uiState.update { current ->
                    current.copy(
                        isBusy = false,
                        activeTransferLabel = null,
                        lastSyncMs = now,
                        remoteBooks = listOf(uploaded) + current.remoteBooks.filterNot { r -> r.id == uploaded.id },
                        statusMessage = "Đã tải lên Drive: ${uploaded.name}"
                    )
                }
            }.onFailure { err -> handleFailure(err) }
        }
    }

    fun downloadRemoteBook(file: DriveBookFile) {
        val token = requireToken() ?: return
        if (file.id in _uiState.value.downloadingFileIds) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    downloadingFileIds = it.downloadingFileIds + file.id,
                    activeTransferLabel = "Đang tải về: ${file.name}",
                    errorMessage = null,
                    statusMessage = null
                )
            }
            val tempDir = File(appContext.cacheDir, "drive_downloads")
            var downloadedTemp: File? = null
            val cachedThumbFile = _uiState.value.thumbnailPaths[file.id]?.let(::File)
            apiClient.downloadBookToFile(
                accessToken = token,
                fileId = file.id,
                destinationDir = tempDir,
                remoteName = file.name
            ).mapCatching { downloaded ->
                downloadedTemp = downloaded
                repository.importLocalFile(
                    sourceFile = downloaded,
                    originalFileName = file.name,
                    driveFileId = file.id,
                    fallbackCoverFile = cachedThumbFile
                )
            }.onSuccess { imported ->
                runCatching { downloadedTemp?.delete() }
                val now = System.currentTimeMillis()
                settingsStore.update { it.copy(driveLastSyncMs = now) }
                _uiState.update {
                    it.copy(
                        isBusy = it.downloadingFileIds.size > 1,
                        downloadingFileIds = it.downloadingFileIds - file.id,
                        activeTransferLabel = null,
                        lastSyncMs = now,
                        statusMessage = "Đã lưu vào mục sách trên máy: ${imported.title}"
                    )
                }
            }.onFailure { err ->
                runCatching { downloadedTemp?.delete() }
                _uiState.update {
                    it.copy(downloadingFileIds = it.downloadingFileIds - file.id)
                }
                handleFailure(err)
            }
        }
    }

    private fun requireToken(): String? {
        val token = accessToken
        if (token.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    isConnected = false,
                    errorMessage = "Vui lòng kết nối tài khoản Google Drive trước."
                )
            }
            return null
        }
        return token
    }

    private fun handleFailure(err: Throwable) {
        if (err is DriveAuthExpiredException) {
            accessToken = null
            _uiState.update {
                it.copy(
                    isBusy = false,
                    isConnected = false,
                    activeTransferLabel = null,
                    errorMessage = err.message
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    isBusy = false,
                    activeTransferLabel = null,
                    errorMessage = err.message ?: "Đã xảy ra lỗi khi đồng bộ Google Drive."
                )
            }
        }
    }

    companion object {
        fun factory(
            appContext: Context,
            repository: BookRepository,
            settingsStore: EInkSettingsStore
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return GoogleDriveSyncViewModel(
                    appContext = appContext.applicationContext,
                    repository = repository,
                    settingsStore = settingsStore
                ) as T
            }
        }
    }
}
