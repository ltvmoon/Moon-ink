package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BookEntity
import com.example.data.BookTitleJsonIndex
import com.example.drive.DRIVE_SCOPE_FILE
import com.example.drive.DRIVE_SCOPE_READONLY
import com.example.drive.DriveBookFile
import com.example.drive.DriveFolderItem
import com.example.drive.DriveSyncUiState
import com.example.drive.GoogleDriveSyncViewModel
import com.example.ui.theme.LocalEInkTone
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GoogleDriveSyncSection(
    viewModel: GoogleDriveSyncViewModel
) {
    val tone = LocalEInkTone.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    var showFolderDialog by remember { mutableStateOf(false) }
    var showSyncDialog by remember { mutableStateOf(false) }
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

    fun startAuthorization(afterAuthorized: (() -> Unit)? = null) {
        if (activity == null) {
            viewModel.onAuthError("Không thể mở cửa sổ xác thực từ màn hình hiện tại.")
            return
        }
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Đồng bộ Google Drive",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tone.inkSecondary
            )
            if (state.isConnected) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.inkPrimary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = "Đã kết nối Drive",
                            tint = tone.inkPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Đã kết nối",
                            style = MaterialTheme.typography.labelSmall,
                            color = tone.inkPrimary
                        )
                    }
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = tone.surfaceElevated,
            border = BorderStroke(1.dp, tone.hairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (state.isConnected) Icons.Filled.CloudDone else Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = tone.inkPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                state.isConnected && state.accountEmail.isNotBlank() -> state.accountEmail
                                state.isConnected -> "Tài khoản Google đã kết nối"
                                state.accountEmail.isNotBlank() -> "${state.accountEmail} (cần kết nối lại)"
                                else -> "Chưa kết nối tài khoản Google"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = tone.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val folderSummary = if (state.folderId.isNotBlank()) {
                            "Thư mục: ${state.folderName.ifBlank { state.folderId }}"
                        } else {
                            "Chưa chỉ định thư mục trên Drive"
                        }
                        Text(
                            text = folderSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.lastSyncMs > 0L) {
                            Text(
                                text = "Đồng bộ gần nhất: ${formatTimestamp(state.lastSyncMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tone.inkSecondary
                            )
                        }
                    }
                }

                if (state.isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = tone.inkPrimary,
                        trackColor = tone.hairline
                    )
                }

                state.errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkPrimary
                    )
                }
                state.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary
                    )
                }

                if (!state.isConnected) {
                    Button(
                        onClick = { startAuthorization() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("drive_connect_button"),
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
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.clearMessages()
                                showFolderDialog = true
                                viewModel.loadFolders()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("drive_folder_button"),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, tone.inkPrimary),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Chọn thư mục",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.disconnect(clearSavedFolder = false) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("drive_disconnect_button"),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, tone.hairline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkSecondary)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Ngắt kết nối Google Drive",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            if (state.folderId.isBlank()) {
                                viewModel.clearMessages()
                                showFolderDialog = true
                                viewModel.loadFolders()
                            } else {
                                viewModel.clearMessages()
                                showSyncDialog = true
                                viewModel.refreshRemoteBooks()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("drive_manage_books_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tone.inkPrimary,
                            contentColor = tone.paperBase
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.folderId.isBlank()) {
                                "Chỉ định thư mục Drive"
                            } else {
                                "Tải lên / Tải về sách offline"
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFolderDialog) {
        GoogleDriveFolderDialog(
            state = state,
            onRefresh = viewModel::loadFolders,
            onSelectFolder = { folder ->
                viewModel.selectFolder(folder)
                showFolderDialog = false
            },
            onCreateFolder = { name ->
                viewModel.createAndSelectFolder(name) {
                    showFolderDialog = false
                }
            },
            onSelectByIdOrUrl = { raw ->
                viewModel.selectFolderByIdOrUrl(raw) {
                    showFolderDialog = false
                }
            },
            onDismiss = { showFolderDialog = false }
        )
    }

    if (showSyncDialog) {
        GoogleDriveSyncDialog(
            state = state,
            onRefresh = viewModel::refreshRemoteBooks,
            onUploadBook = viewModel::uploadLocalBook,
            onDownloadBook = viewModel::downloadRemoteBook,
            onChangeFolder = {
                showSyncDialog = false
                showFolderDialog = true
                viewModel.loadFolders()
            },
            onReconnect = {
                startAuthorization {
                    viewModel.refreshRemoteBooks()
                }
            },
            onDismiss = { showSyncDialog = false }
        )
    }
}

@Composable
private fun GoogleDriveFolderDialog(
    state: DriveSyncUiState,
    onRefresh: () -> Unit,
    onSelectFolder: (DriveFolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onSelectByIdOrUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    var newFolderName by remember { mutableStateOf("Moon-Ink Books") }
    var folderLinkOrId by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(10.dp),
            color = tone.paperBase,
            border = BorderStroke(1.dp, tone.inkPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Chọn thư mục Google Drive",
                        style = MaterialTheme.typography.titleMedium,
                        color = tone.inkPrimary
                    )
                    Row {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Tải lại danh sách thư mục",
                                tint = tone.inkPrimary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Đóng",
                                tint = tone.inkPrimary
                            )
                        }
                    }
                }

                if (state.isBusy) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = tone.inkPrimary,
                        trackColor = tone.hairline
                    )
                }

                state.errorMessage?.let { msg ->
                    Text(text = msg, style = MaterialTheme.typography.bodySmall, color = tone.inkPrimary)
                }

                // Create new folder row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Tạo thư mục mới") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = eInkTextFieldColors()
                    )
                    Button(
                        onClick = { onCreateFolder(newFolderName) },
                        enabled = !state.isBusy && newFolderName.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("drive_create_folder_button"),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tone.inkPrimary,
                            contentColor = tone.paperBase
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = "Tạo thư mục mới",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Paste Drive folder ID or URL row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = folderLinkOrId,
                        onValueChange = { folderLinkOrId = it },
                        label = { Text("Hoặc dán link / ID thư mục") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = eInkTextFieldColors()
                    )
                    OutlinedButton(
                        onClick = { onSelectByIdOrUrl(folderLinkOrId) },
                        enabled = !state.isBusy && folderLinkOrId.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("drive_paste_folder_button"),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, tone.inkPrimary),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = "Dùng ID hoặc link thư mục",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = tone.hairline)

                Text(
                    text = "Thư mục hiện có trên Drive",
                    style = MaterialTheme.typography.labelLarge,
                    color = tone.inkSecondary
                )

                if (state.folders.isEmpty() && !state.isBusy) {
                    Text(
                        text = "Không tìm thấy thư mục nào. Hãy tạo thư mục mới ở trên hoặc dán link/ID thư mục.",
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(state.folders, key = { it.id }) { folder ->
                            val selected = folder.id == state.folderId
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { onSelectFolder(folder) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) tone.inkPrimary else tone.surfaceElevated,
                                border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Folder,
                                        contentDescription = null,
                                        tint = if (selected) tone.paperBase else tone.inkPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = folder.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (selected) tone.paperBase else tone.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = "Đang chọn",
                                            tint = tone.paperBase,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleDriveSyncDialog(
    state: DriveSyncUiState,
    onRefresh: () -> Unit,
    onUploadBook: (BookEntity) -> Unit,
    onDownloadBook: (DriveBookFile) -> Unit,
    onChangeFolder: () -> Unit,
    onReconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Upload, 1 = Download

    val normalizedLocalTitles = remember(state.localBooks) {
        state.localBooks.map { BookTitleJsonIndex.normalizeVietnamese(it.title) }.toSet()
    }

    LaunchedEffect(Unit) {
        if (state.isConnected && state.folderId.isNotBlank() && state.remoteBooks.isEmpty()) {
            onRefresh()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(10.dp),
            color = tone.paperBase,
            border = BorderStroke(1.dp, tone.inkPrimary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Đồng bộ sách Google Drive",
                            style = MaterialTheme.typography.titleMedium,
                            color = tone.inkPrimary
                        )
                        Text(
                            text = "Thư mục: ${state.folderName.ifBlank { state.folderId }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("drive_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Làm mới thư mục Drive",
                                tint = tone.inkPrimary
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Đóng",
                                tint = tone.inkPrimary
                            )
                        }
                    }
                }

                // 0ms Discrete Tab Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DriveTabButton(
                        label = "Tải lên Drive (${state.localBooks.size})",
                        selected = selectedTab == 0,
                        testTag = "drive_tab_upload",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 0 }
                    )
                    DriveTabButton(
                        label = "Tải về offline (${state.remoteBooks.size})",
                        selected = selectedTab == 1,
                        testTag = "drive_tab_download",
                        modifier = Modifier.weight(1f),
                        onClick = { selectedTab = 1 }
                    )
                }

                if (state.isBusy) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                }

                state.errorMessage?.let { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (!state.isConnected) {
                            OutlinedButton(
                                onClick = onReconnect,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Kết nối lại")
                            }
                        }
                    }
                }

                state.statusMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary
                    )
                }

                HorizontalDivider(color = tone.hairline)

                if (selectedTab == 0) {
                    if (state.localBooks.isEmpty()) {
                        Text(
                            text = "Bạn chưa nhập sách cá nhân nào (EPUB/PDF/TXT) để tải lên Drive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.localBooks, key = { it.id }) { book ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(6.dp),
                                    color = tone.surfaceElevated,
                                    border = BorderStroke(1.dp, tone.hairline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = book.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = tone.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${book.format.name} · ${book.totalPages} trang",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tone.inkSecondary
                                            )
                                        }
                                        Button(
                                            onClick = { onUploadBook(book) },
                                            enabled = !state.isBusy && state.isConnected,
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = tone.inkPrimary,
                                                contentColor = tone.paperBase
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudUpload,
                                                contentDescription = "Tải ${book.title} lên Drive",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tải lên")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (state.remoteBooks.isEmpty() && !state.isBusy) {
                        Text(
                            text = "Thư mục Drive này chưa có tệp sách EPUB, PDF, CBR hoặc TXT nào.",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.remoteBooks, key = { it.id }) { file ->
                                val baseTitle = file.name.substringBeforeLast('.')
                                val alreadyExists = BookTitleJsonIndex.normalizeVietnamese(baseTitle) in normalizedLocalTitles
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(6.dp),
                                    color = tone.surfaceElevated,
                                    border = BorderStroke(1.dp, tone.hairline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = file.name,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                color = tone.inkPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sizeLabel = formatFileSize(file.sizeBytes)
                                            val statusLabel = if (alreadyExists) " · Đã có trên máy" else ""
                                            Text(
                                                text = "$sizeLabel$statusLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = tone.inkSecondary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onDownloadBook(file) },
                                            enabled = !state.isBusy && state.isConnected,
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            border = BorderStroke(1.dp, tone.inkPrimary),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudDownload,
                                                contentDescription = "Tải ${file.name} về đọc offline",
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(if (alreadyExists) "Tải lại" else "Tải về")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onChangeFolder,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, tone.hairline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkSecondary)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đổi thư mục")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = tone.inkPrimary,
                            contentColor = tone.paperBase
                        )
                    ) {
                        Text("Xong")
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveTabButton(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tone = LocalEInkTone.current
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (selected) tone.inkPrimary else tone.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) tone.paperBase else tone.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun eInkTextFieldColors() = LocalEInkTone.current.let { tone ->
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tone.inkPrimary,
        unfocusedBorderColor = tone.hairline,
        focusedTextColor = tone.inkPrimary,
        unfocusedTextColor = tone.inkPrimary,
        focusedLabelColor = tone.inkPrimary,
        unfocusedLabelColor = tone.inkSecondary,
        cursorColor = tone.inkPrimary
    )
}

private fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> "Không rõ dung lượng"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
}

private fun formatTimestamp(ms: Long): String = runCatching {
    SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ms))
}.getOrDefault("")

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
