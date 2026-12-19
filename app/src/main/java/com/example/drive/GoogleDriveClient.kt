package com.example.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class DriveAuthExpiredException(message: String = "Phiên đăng nhập Google Drive đã hết hạn. Vui lòng kết nối lại.") :
    IllegalStateException(message)

data class DriveFolderItem(
    val id: String,
    val name: String
)

data class DriveBookFile(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedTime: String,
    val thumbnailLink: String? = null,
    val hasThumbnail: Boolean = false
)

object DriveSecurityHelpers {
    private val DRIVE_ID_REGEX = Regex("^[A-Za-z0-9_-]{8,128}$")
    private val DRIVE_FOLDER_URL_REGEX = Regex("folders/([A-Za-z0-9_-]{8,128})")
    private val DRIVE_ID_PARAM_REGEX = Regex("[?&]id=([A-Za-z0-9_-]{8,128})")

    fun escapeQueryValue(raw: String): String =
        raw.replace("\\", "\\\\").replace("'", "\\'")

    fun isValidDriveId(id: String): Boolean = DRIVE_ID_REGEX.matches(id.trim())

    fun extractFolderId(input: String): String? {
        val trimmed = input.trim()
        if (isValidDriveId(trimmed)) return trimmed
        DRIVE_FOLDER_URL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        DRIVE_ID_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    fun sanitizeFileName(rawName: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^\\p{L}\\p{N}._\\- ]"), "_")
            .trim()
            .ifBlank { "drive_book_${System.currentTimeMillis()}.txt" }
        return base.take(120)
    }

    fun isSupportedBookFileName(name: String, mimeType: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".epub") ||
            lower.endsWith(".pdf") ||
            lower.endsWith(".txt") ||
            lower.endsWith(".cbr") ||
            lower.endsWith(".cbz") ||
            mimeType == "application/epub+zip" ||
            mimeType == "application/pdf" ||
            mimeType == "text/plain" ||
            mimeType == "application/x-cbr" ||
            mimeType == "application/vnd.comicbook-rar" ||
            mimeType == "application/vnd.comicbook+zip" ||
            mimeType == "application/x-cbz"
    }

    fun mimeTypeForFile(name: String): String = when {
        name.endsWith(".epub", true) -> "application/epub+zip"
        name.endsWith(".pdf", true) -> "application/pdf"
        name.endsWith(".cbr", true) -> "application/x-cbr"
        name.endsWith(".cbz", true) -> "application/vnd.comicbook+zip"
        else -> "text/plain"
    }

    fun formatLabelForFile(name: String, mimeType: String): String {
        val lower = name.lowercase()
        return when {
            lower.endsWith(".epub") || mimeType == "application/epub+zip" -> "EPUB"
            lower.endsWith(".pdf") || mimeType == "application/pdf" -> "PDF"
            lower.endsWith(".cbr") || lower.endsWith(".cbz") ||
                mimeType.contains("comicbook") || mimeType == "application/x-cbr" || mimeType == "application/x-cbz" -> "CBR"
            else -> "TXT"
        }
    }

    fun isTrustedGoogleThumbnailUrl(rawUrl: String): Boolean {
        val parsed = runCatching { rawUrl.toHttpUrl() }.getOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase()
        return host == "drive.google.com" ||
            host.endsWith(".googleusercontent.com") ||
            host == "lh3.googleusercontent.com" ||
            host.endsWith(".googleapis.com")
    }
}

class GoogleDriveApiClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    suspend fun fetchUserEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        httpClient.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val body = resp.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrNull() ?: return@withContext null
            json.optJSONObject("user")?.optString("emailAddress")?.takeIf { it.isNotBlank() }
        }
    }

    suspend fun listFolders(accessToken: String): Result<List<DriveFolderItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "mimeType = 'application/vnd.google-apps.folder' and trashed = false")
                .addQueryParameter("fields", "files(id,name)")
                .addQueryParameter("orderBy", "name_natural")
                .addQueryParameter("pageSize", "100")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Không thể tải danh sách thư mục (${resp.code}).")
                }
                val arr = JSONObject(body).optJSONArray("files") ?: JSONArray()
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        if (DriveSecurityHelpers.isValidDriveId(id) && name.isNotBlank()) {
                            add(DriveFolderItem(id = id, name = name))
                        }
                    }
                }
            }
        }
    }

    suspend fun getFolderMetadata(accessToken: String, folderId: String): Result<DriveFolderItem> = withContext(Dispatchers.IO) {
        runCatching {
            require(DriveSecurityHelpers.isValidDriveId(folderId)) { "ID thư mục Google Drive không hợp lệ." }
            val url = "https://www.googleapis.com/drive/v3/files/$folderId".toHttpUrl().newBuilder()
                .addQueryParameter("fields", "id,name,mimeType,trashed")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Không tìm thấy thư mục Drive (${resp.code}).")
                }
                val obj = JSONObject(body)
                require(obj.optString("mimeType") == "application/vnd.google-apps.folder") {
                    "ID đã nhập không phải là thư mục Google Drive."
                }
                require(!obj.optBoolean("trashed", false)) {
                    "Thư mục này đang nằm trong thùng rác."
                }
                DriveFolderItem(id = obj.getString("id"), name = obj.optString("name", "Thư mục Drive"))
            }
        }
    }

    suspend fun createFolder(accessToken: String, folderName: String): Result<DriveFolderItem> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = folderName.trim()
            require(cleanName.isNotEmpty()) { "Tên thư mục không được để trống." }
            val metadata = JSONObject()
                .put("name", cleanName)
                .put("mimeType", "application/vnd.google-apps.folder")
                .toString()

            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("fields", "id,name")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .post(metadata.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Không thể tạo thư mục trên Drive (${resp.code}).")
                }
                val obj = JSONObject(body)
                DriveFolderItem(id = obj.getString("id"), name = obj.optString("name", cleanName))
            }
        }
    }

    suspend fun listBooksInFolder(accessToken: String, folderId: String): Result<List<DriveBookFile>> = withContext(Dispatchers.IO) {
        runCatching {
            require(DriveSecurityHelpers.isValidDriveId(folderId)) { "ID thư mục Google Drive không hợp lệ." }
            val escapedParent = DriveSecurityHelpers.escapeQueryValue(folderId)
            val url = "https://www.googleapis.com/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("q", "'$escapedParent' in parents and trashed = false")
                .addQueryParameter("fields", "files(id,name,mimeType,size,modifiedTime,thumbnailLink,hasThumbnail)")
                .addQueryParameter("orderBy", "modifiedTime desc")
                .addQueryParameter("pageSize", "100")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Không thể tải danh sách sách từ Drive (${resp.code}).")
                }
                val arr = JSONObject(body).optJSONArray("files") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val id = obj.optString("id")
                        val name = obj.optString("name")
                        val mime = obj.optString("mimeType")
                        val thumb = obj.optString("thumbnailLink").takeIf { it.isNotBlank() }
                        val hasThumb = obj.optBoolean("hasThumbnail", thumb != null)
                        if (DriveSecurityHelpers.isValidDriveId(id) &&
                            DriveSecurityHelpers.isSupportedBookFileName(name, mime)
                        ) {
                            add(
                                DriveBookFile(
                                    id = id,
                                    name = name,
                                    mimeType = mime,
                                    sizeBytes = obj.optString("size").toLongOrNull() ?: 0L,
                                    modifiedTime = obj.optString("modifiedTime"),
                                    thumbnailLink = thumb,
                                    hasThumbnail = hasThumb
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun uploadBook(
        accessToken: String,
        folderId: String,
        localFile: File,
        remoteFileName: String
    ): Result<DriveBookFile> = withContext(Dispatchers.IO) {
        runCatching {
            require(DriveSecurityHelpers.isValidDriveId(folderId)) { "ID thư mục Google Drive không hợp lệ." }
            require(localFile.exists() && localFile.isFile) { "Không tìm thấy tệp sách trên thiết bị." }

            val safeName = DriveSecurityHelpers.sanitizeFileName(remoteFileName)
            val mimeType = DriveSecurityHelpers.mimeTypeForFile(safeName)

            val metadataJson = JSONObject()
                .put("name", safeName)
                .put("parents", JSONArray().put(folderId))
                .toString()

            val multipartBody = MultipartBody.Builder()
                .setType("multipart/related".toMediaType())
                .addPart(metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .addPart(localFile.asRequestBody(mimeType.toMediaType()))
                .build()

            val url = "https://www.googleapis.com/upload/drive/v3/files".toHttpUrl().newBuilder()
                .addQueryParameter("uploadType", "multipart")
                .addQueryParameter("fields", "id,name,mimeType,size,modifiedTime")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .post(multipartBody)
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Tải sách lên Google Drive thất bại (${resp.code}).")
                }
                val obj = JSONObject(body)
                DriveBookFile(
                    id = obj.getString("id"),
                    name = obj.optString("name", safeName),
                    mimeType = obj.optString("mimeType", mimeType),
                    sizeBytes = obj.optString("size").toLongOrNull() ?: localFile.length(),
                    modifiedTime = obj.optString("modifiedTime")
                )
            }
        }
    }

    suspend fun downloadBookToFile(
        accessToken: String,
        fileId: String,
        destinationDir: File,
        remoteName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(DriveSecurityHelpers.isValidDriveId(fileId)) { "ID tệp Google Drive không hợp lệ." }
            destinationDir.mkdirs()
            val safeName = DriveSecurityHelpers.sanitizeFileName(remoteName)
            val target = File(destinationDir, safeName)

            val canonicalDir = destinationDir.canonicalPath
            val canonicalTarget = target.canonicalPath
            require(canonicalTarget.startsWith(canonicalDir + File.separator)) {
                "Tên tệp không hợp lệ."
            }

            val url = "https://www.googleapis.com/drive/v3/files/$fileId".toHttpUrl().newBuilder()
                .addQueryParameter("alt", "media")
                .build()

            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (resp.code == 401) throw DriveAuthExpiredException()
                    error("Tải sách về máy thất bại (${resp.code}).")
                }
                val body = resp.body ?: error("Nội dung tệp rỗng.")
                body.byteStream().use { input ->
                    FileOutputStream(target).use { output ->
                        input.copyTo(output)
                    }
                }
                target
            }
        }
    }

    suspend fun downloadThumbnailToFile(
        accessToken: String,
        fileId: String,
        thumbnailUrl: String,
        destinationDir: File
    ): File? = withContext(Dispatchers.IO) {
        if (!DriveSecurityHelpers.isValidDriveId(fileId)) return@withContext null
        if (!DriveSecurityHelpers.isTrustedGoogleThumbnailUrl(thumbnailUrl)) return@withContext null
        destinationDir.mkdirs()
        val target = File(destinationDir, "$fileId.jpg")
        val canonicalDir = destinationDir.canonicalPath
        if (!target.canonicalPath.startsWith(canonicalDir + File.separator)) return@withContext null
        if (target.exists() && target.length() > 0L) return@withContext target

        val maxBytes = 2 * 1024 * 1024L
        runCatching {
            val request = Request.Builder()
                .url(thumbnailUrl)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val body = resp.body ?: return@runCatching null
                val contentLength = body.contentLength()
                if (contentLength > maxBytes) return@runCatching null
                val tmp = File(destinationDir, "$fileId.tmp")
                var totalRead = 0L
                body.byteStream().use { input ->
                    FileOutputStream(tmp).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalRead += read
                            if (totalRead > maxBytes) {
                                tmp.delete()
                                return@runCatching null
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                }
                if (totalRead > 0L && tmp.renameTo(target)) target else {
                    tmp.delete()
                    null
                }
            }
        }.getOrNull()
    }
}
