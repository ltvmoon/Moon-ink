package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.drive.DRIVE_SCOPE_FILE
import com.example.drive.DRIVE_SCOPE_READONLY
import com.example.drive.DriveBookFile
import com.example.drive.DriveSecurityHelpers
import com.example.drive.GoogleDriveSyncViewModel
import com.example.ui.theme.LocalEInkTone
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

@Composable
fun rememberCachedCoverBitmap(filePath: String?): Bitmap? {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = filePath) {
        value = if (filePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                val file = File(filePath)
                if (!file.exists() || file.length() <= 0L) return@withContext null
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            }
        }
    }
    return bitmap
}

@Composable
fun rememberDriveAuthStarter(
    viewModel: GoogleDriveSyncViewModel
): (onAuthorized: (() -> Unit)?) -> Unit {
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val authLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK || activity == null) {
            pendingAction = null
            viewModel.onAuthError("Đã hủy kết nối Google Drive.")
            return@rememberLauncherForActivityResult
        }
        runCatching {
            val authResult = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(result.data)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                viewModel.onAuthorized(token)
                pendingAction?.invoke()
            } else {
                viewModel.onAuthError("Không nhận được quyền truy cập Google Drive.")
            }
        }.onFailure { err ->
            viewModel.onAuthError(err.localizedMessage ?: "Không thể hoàn tất đăng nhập Google Drive.")
        }
        pendingAction = null
    }

    return remember(activity, viewModel) {
        { afterAuthorized ->
            if (activity == null) {
                viewModel.onAuthError("Không thể mở cửa sổ xác thực từ màn hình hiện tại.")
            } else {
                pendingAction = afterAuthorized
                val authRequest = AuthorizationRequest.builder()
                    .setRequestedScopes(
                        listOf(
                            Scope(DRIVE_SCOPE_FILE),
                            Scope(DRIVE_SCOPE_READONLY)
                        )
                    )
                    .build()

                Identity.getAuthorizationClient(activity)
                    .authorize(authRequest)
                    .addOnSuccessListener { result ->
                        if (result.hasResolution()) {
                            val intentSender = result.pendingIntent?.intentSender
                            if (intentSender != null) {
                                authLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                            } else {
                                pendingAction = null
                                viewModel.onAuthError("Không thể mở hộp thoại cấp quyền Google Drive.")
                            }
                        } else {
                            val token = result.accessToken
                            if (!token.isNullOrBlank()) {
                                viewModel.onAuthorized(token)
                                pendingAction?.invoke()
                                pendingAction = null
                            } else {
                                pendingAction = null
                                viewModel.onAuthError("Không nhận được mã truy cập Google Drive.")
                            }
                        }
                    }
                    .addOnFailureListener { err ->
                        pendingAction = null
                        viewModel.onAuthError(err.localizedMessage ?: "Không thể kết nối Google Drive.")
                    }
            }
        }
    }
}

@Composable
fun LibraryDriveSection(
    viewModel: GoogleDriveSyncViewModel,
    columns: Int,
    onOpenSettings: () -> Unit
) {
    val tone = LocalEInkTone.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val startAuth = rememberDriveAuthStarter(viewModel)

    // Only show Drive section on Home once a Drive folder has been specified.
    if (state.folderId.isBlank()) return

    val pendingBooks = remember(state.remoteBooks, state.downloadedDriveIds, state.normalizedLocalTitles) {
        state.pendingRemoteBooks
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_drive_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(color = tone.hairline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (state.isConnected) Icons.Filled.CloudDone else Icons.Filled.Cloud,
                    contentDescription = null,
                    tint = tone.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isConnected) {
                            "Google Drive (${pendingBooks.size})"
                        } else {
                            "Google Drive"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = tone.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Thư mục: ${state.folderName.ifBlank { state.folderId }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (state.isConnected) {
                IconButton(
                    onClick = { viewModel.refreshRemoteBooks() },
                    modifier = Modifier.testTag("home_drive_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Làm mới thư mục Google Drive",
                        tint = tone.inkPrimary
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, tone.hairline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkSecondary)
                ) {
                    Text("Cài đặt")
                }
            }
        }

        if (state.isBusy) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = tone.inkPrimary,
                trackColor = tone.hairline
            )
            state.activeTransferLabel?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = tone.inkSecondary
                )
            }
        }

        state.errorMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = tone.inkPrimary
            )
        }

        if (!state.isConnected) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                color = tone.surfaceElevated,
                border = BorderStroke(1.dp, tone.hairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kết nối lại Google Drive để xem và tải sách EPUB, PDF, CBR về máy.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary
                    )
                    Button(
                        onClick = { startAuth { viewModel.refreshRemoteBooks() } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("home_drive_reconnect_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tone.inkPrimary,
                            contentColor = tone.paperBase
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cloud,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kết nối Google Drive")
                    }
                }
            }
        } else if (pendingBooks.isEmpty() && !state.isBusy) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(6.dp),
                color = tone.surfaceElevated,
                border = BorderStroke(1.dp, tone.hairline)
            ) {
                Text(
                    text = if (state.remoteBooks.isEmpty()) {
                        "Chưa tìm thấy tệp EPUB, PDF, CBR hoặc TXT nào trong thư mục Drive này."
                    } else {
                        "Tất cả sách trong thư mục Drive đã được tải về mục sách trên máy."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.inkSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            val rows = pendingBooks.chunked(columns.coerceAtLeast(1))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rows.forEach { rowFiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowFiles.forEach { file ->
                            DriveBookHomeCard(
                                file = file,
                                thumbnailPath = state.thumbnailPaths[file.id],
                                isDownloading = file.id in state.downloadingFileIds,
                                downloadEnabled = !state.isBusy || file.id !in state.downloadingFileIds,
                                modifier = Modifier.weight(1f),
                                onDownload = { viewModel.downloadRemoteBook(file) }
                            )
                        }
                        repeat(columns - rowFiles.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveBookHomeCard(
    file: DriveBookFile,
    thumbnailPath: String?,
    isDownloading: Boolean,
    downloadEnabled: Boolean,
    modifier: Modifier = Modifier,
    onDownload: () -> Unit
) {
    val tone = LocalEInkTone.current
    val coverBitmap = rememberCachedCoverBitmap(thumbnailPath)
    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }
    val formatLabel = remember(file.name, file.mimeType) {
        DriveSecurityHelpers.formatLabelForFile(file.name, file.mimeType)
    }
    val displayTitle = remember(file.name) {
        file.name.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { file.name }
    }

    Surface(
        modifier = modifier.testTag("drive_home_card_${file.id}"),
        shape = RoundedCornerShape(4.dp),
        color = tone.surfaceElevated,
        border = BorderStroke(1.dp, tone.hairline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.75f)
                    .background(tone.paperBase)
                    .border(width = 0.5.dp, color = tone.hairline)
            ) {
                if (coverBitmap != null) {
                    Image(
                        bitmap = coverBitmap.asImageBitmap(),
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        colorFilter = grayscaleFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cloud,
                            contentDescription = null,
                            tint = tone.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = tone.inkPrimary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = formatDriveSize(file.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = tone.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Format tag in top-left corner
                Surface(
                    shape = RoundedCornerShape(2.dp),
                    color = tone.paperBase.copy(alpha = 0.92f),
                    border = BorderStroke(0.5.dp, tone.inkSecondary),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = formatLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.inkPrimary,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tone.inkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Drive · ${formatDriveSize(file.sizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tone.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = onDownload,
                    enabled = downloadEnabled && !isDownloading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("drive_home_download_${file.id}"),
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tone.inkPrimary,
                        contentColor = tone.paperBase
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = "Tải $displayTitle về máy",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDownloading) "Đang tải..." else "Tải về",
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun formatDriveSize(bytes: Long): String = when {
    bytes <= 0L -> "Chưa rõ dung lượng"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
}

private tailrec fun Context.findOwnerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findOwnerActivity()
    else -> null
}
