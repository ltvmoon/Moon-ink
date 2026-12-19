package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookEntity
import com.example.data.BundledLibrary
import com.example.data.CategoryEntity
import com.example.data.FolderEntity
import com.example.data.SupportLinkEntity
import com.example.drive.LocalGoogleDriveSyncViewModel
import com.example.eink.AmbientLightState
import com.example.eink.EInkSettings
import com.example.eink.eInkOpticalSurface
import com.example.quotes.LocalQuoteUiState
import com.example.quotes.QuoteSchedulerMath
import com.example.ui.LibraryFilterTab
import com.example.ui.LibraryUiState
import com.example.ui.components.AssignBookCategoriesDialog
import com.example.ui.components.CategoryEditorDialog
import com.example.ui.components.EInkSettingsSheet
import com.example.ui.components.LibraryDriveSection
import com.example.ui.components.PixelIconCanvas
import com.example.ui.components.QuoteHomeCard
import com.example.ui.components.rememberCachedCoverBitmap
import com.example.ui.theme.LocalEInkTone
import kotlin.math.roundToInt

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    settings: EInkSettings,
    ambientLight: AmbientLightState,
    onOpenBook: (String) -> Unit,
    onOpenStats: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilterTab: (LibraryFilterTab) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onCreateCategory: (String, String) -> Unit,
    onUpdateCategory: (CategoryEntity, String, String) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit,
    onToggleBookCategory: (String, String, Boolean) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onImportUri: (Uri) -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    onMoveBookToFolder: (String, String?) -> Unit,
    onGoToPage: (Int) -> Unit,
    onAddSupportLink: (String, String, String) -> Unit,
    onDeleteSupportLink: (String) -> Unit,
    onUpdateSettings: ((EInkSettings) -> EInkSettings) -> Unit,
    onClearMessage: () -> Unit,
    onOpenBankQr: () -> Unit = {}
) {
    val context = LocalContext.current
    val tone = LocalEInkTone.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showAddLinkDialog by remember { mutableStateOf(false) }
    var showPayPalDialog by remember { mutableStateOf(false) }
    var bookToMove by remember { mutableStateOf<BookEntity?>(null) }
    var bookToDelete by remember { mutableStateOf<BookEntity?>(null) }
    var bookToTagCategory by remember { mutableStateOf<BookEntity?>(null) }
    var showCategoryEditor by remember { mutableStateOf(false) }
    var categoryToEdit by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryToDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    val driveViewModel = LocalGoogleDriveSyncViewModel.current
    val quoteUiState = LocalQuoteUiState.current

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportUri(uri)
        }
    }

    LaunchedEffect(uiState.message) {
        val msg = uiState.message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearMessage()
        }
    }

    val lightLabel = if (settings.ambientMatchingEnabled) {
        if (ambientLight.sensorAvailable) "${ambientLight.smoothedLux.roundToInt()} lux"
        else "Cảm biến N/A"
    } else {
        "Sáng ${(settings.manualBrightness * 100).roundToInt()}%"
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .eInkOpticalSurface(settings, ambientLight),
        containerColor = tone.paperBase,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = tone.inkPrimary,
                    contentColor = tone.paperBase
                )
            }
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val columns = if (maxWidth >= 600.dp) 3 else 2

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                item(key = "header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_moon_ink_brand),
                                contentDescription = "Biểu tượng Moon-Ink",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .testTag("home_app_icon")
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Moon-Ink",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = tone.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${settings.paperTone.label} • $lightLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tone.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenStats,
                                modifier = Modifier.testTag("open_stats_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BarChart,
                                    contentDescription = "Thống kê và Linh thú",
                                    tint = tone.inkPrimary
                                )
                            }
                            IconButton(
                                onClick = onToggleSearch,
                                modifier = Modifier.testTag("toggle_search_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
                                    contentDescription = "Tìm kiếm sách",
                                    tint = tone.inkPrimary
                                )
                            }
                            IconButton(
                                onClick = { showSettingsSheet = true },
                                modifier = Modifier.testTag("open_library_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Cài đặt E-Ink",
                                    tint = tone.inkPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    importLauncher.launch(
                                        arrayOf(
                                            "application/epub+zip",
                                            "application/pdf",
                                            "text/plain",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("import_book_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Nhập sách EPUB, PDF, CBR, TXT",
                                    tint = tone.inkPrimary
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = tone.hairline)
                }

                // Search bar (JSON index Vietnamese accent-insensitive)
                if (uiState.isSearchActive) {
                    item(key = "search_bar") {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Tìm tên sách / tác giả (có hoặc không dấu)...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tone.inkSecondary
                                )
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = tone.inkSecondary
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Xóa từ khóa",
                                            tint = tone.inkSecondary
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = tone.inkPrimary,
                                unfocusedBorderColor = tone.hairline,
                                focusedTextColor = tone.inkPrimary,
                                unfocusedTextColor = tone.inkPrimary,
                                cursorColor = tone.inkPrimary,
                                focusedContainerColor = tone.surfaceElevated,
                                unfocusedContainerColor = tone.surfaceElevated
                            )
                        )
                    }
                }

                // Daily book quote card above folder/category bar
                val currentQuote = quoteUiState?.activeQuote
                if (currentQuote != null) {
                    item(key = "daily_quote_card") {
                        QuoteHomeCard(
                            quote = currentQuote,
                            scheduleSummary = QuoteSchedulerMath.buildScheduleSummary(settings),
                            onRefreshQuote = quoteUiState.onRefreshQuote
                        )
                    }
                }

                // Top segmented filter switcher: Thư mục | Danh mục (với icon pixel)
                item(key = "filter_mode_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterModeTabChip(
                            label = "Thư mục",
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Folder,
                                    contentDescription = null,
                                    tint = if (uiState.activeFilterTab == LibraryFilterTab.FOLDERS) tone.paperBase else tone.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            selected = uiState.activeFilterTab == LibraryFilterTab.FOLDERS,
                            testTag = "tab_folders",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectFilterTab(LibraryFilterTab.FOLDERS) }
                        )
                        FilterModeTabChip(
                            label = "Danh mục (${uiState.categories.size})",
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Category,
                                    contentDescription = null,
                                    tint = if (uiState.activeFilterTab == LibraryFilterTab.CATEGORIES) tone.paperBase else tone.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            selected = uiState.activeFilterTab == LibraryFilterTab.CATEGORIES,
                            testTag = "tab_categories",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSelectCategory(null)
                                onSelectFilterTab(LibraryFilterTab.CATEGORIES)
                            }
                        )
                    }
                }

                // Folder filter strip (when in Thư mục tab)
                if (uiState.activeFilterTab == LibraryFilterTab.FOLDERS) {
                    item(key = "folders") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FolderFilterChip(
                                label = "Tất cả (${uiState.books.size})",
                                selected = uiState.selectedFolderId == null,
                                testTag = "folder_chip_all",
                                onClick = { onSelectFolder(null) }
                            )
                            uiState.folders.forEach { folder ->
                                val count = uiState.books.count { it.folderId == folder.id }
                                FolderFilterChip(
                                    label = "${folder.name} ($count)",
                                    selected = uiState.selectedFolderId == folder.id,
                                    testTag = "folder_chip_${folder.id}",
                                    onClick = { onSelectFolder(folder.id) }
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .testTag("create_folder_chip")
                                    .clickable { showCreateFolderDialog = true },
                                shape = RoundedCornerShape(4.dp),
                                color = tone.paperBase,
                                border = BorderStroke(1.dp, tone.hairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CreateNewFolder,
                                        contentDescription = "Tạo thư mục mới",
                                        tint = tone.inkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Thư mục mới",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tone.inkPrimary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Category Folder-style view or active selected category header
                    val selectedCategory = uiState.categories.firstOrNull { it.id == uiState.selectedCategoryId }
                    if (selectedCategory == null) {
                        item(key = "categories_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Lọc theo danh mục tùy chỉnh",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tone.inkSecondary
                                )
                                OutlinedButton(
                                    onClick = {
                                        categoryToEdit = null
                                        showCategoryEditor = true
                                    },
                                    border = BorderStroke(1.dp, tone.inkPrimary),
                                    modifier = Modifier.testTag("create_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        tint = tone.inkPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Tạo mới",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tone.inkPrimary
                                    )
                                }
                            }
                        }

                        if (uiState.categories.isEmpty()) {
                            item(key = "categories_empty") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(6.dp),
                                    color = tone.surfaceElevated,
                                    border = BorderStroke(1.dp, tone.hairline)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp, horizontal = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PixelIconCanvas(
                                            iconId = "bow",
                                            inkColor = tone.inkSecondary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        Text(
                                            text = "Chưa có danh mục nào",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tone.inkPrimary
                                        )
                                        Text(
                                            text = "Tạo danh mục riêng với 30 icon pixel trắng đen để phân loại đầu sách.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tone.inkSecondary
                                        )
                                    }
                                }
                            }
                        } else {
                            val catRows = uiState.categories.chunked(columns)
                            items(
                                count = catRows.size,
                                key = { idx -> "cat_row_$idx" }
                            ) { rowIdx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    val rowCats = catRows[rowIdx]
                                    rowCats.forEach { category ->
                                        val count = uiState.categoryBookCountMap[category.id] ?: 0
                                        CategoryFolderCard(
                                            category = category,
                                            bookCount = count,
                                            modifier = Modifier.weight(1f),
                                            onOpen = { onSelectCategory(category.id) },
                                            onEdit = {
                                                categoryToEdit = category
                                                showCategoryEditor = true
                                            },
                                            onDelete = { categoryToDelete = category }
                                        )
                                    }
                                    repeat(columns - rowCats.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "selected_category_bar") {
                            val count = uiState.categoryBookCountMap[selectedCategory.id] ?: 0
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(4.dp),
                                color = tone.surfaceElevated,
                                border = BorderStroke(1.5.dp, tone.inkPrimary)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { onSelectCategory(null) },
                                        modifier = Modifier.testTag("back_to_categories_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Quay lại danh sách danh mục",
                                            tint = tone.inkPrimary
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(tone.paperBase, RoundedCornerShape(4.dp))
                                            .border(1.dp, tone.hairline, RoundedCornerShape(4.dp))
                                            .padding(4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PixelIconCanvas(
                                            iconId = selectedCategory.iconId,
                                            inkColor = tone.inkPrimary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedCategory.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = tone.inkPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$count cuốn sách",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = tone.inkSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            categoryToEdit = selectedCategory
                                            showCategoryEditor = true
                                        },
                                        modifier = Modifier.testTag("edit_selected_category_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Chỉnh sửa danh mục",
                                            tint = tone.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.isImporting) {
                    item(key = "importing") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp),
                            color = tone.surfaceElevated,
                            border = BorderStroke(1.dp, tone.hairline)
                        ) {
                            Text(
                                text = "Đang nhập và phân tích sách...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = tone.inkPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                val showBooksGrid = uiState.activeFilterTab == LibraryFilterTab.FOLDERS || uiState.selectedCategoryId != null
                if (showBooksGrid) {
                    item(key = "local_books_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_books_section_header"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sách có sẵn trong máy (${uiState.totalFilteredCount})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tone.inkPrimary
                            )
                        }
                    }
                    // Book Grid (max 10 books/page)
                    if (uiState.pageItems.isEmpty()) {
                        item(key = "empty_state") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(6.dp),
                                color = tone.surfaceElevated,
                                border = BorderStroke(1.dp, tone.hairline)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = tone.inkSecondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = when {
                                            uiState.searchQuery.isNotBlank() -> "Không tìm thấy sách phù hợp"
                                            uiState.activeFilterTab == LibraryFilterTab.CATEGORIES -> "Danh mục này chưa có sách"
                                            else -> "Thư mục này chưa có sách"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = tone.inkPrimary
                                    )
                                    Text(
                                        text = when {
                                            uiState.searchQuery.isNotBlank() -> "Thử tìm bằng từ khóa khác hoặc không dấu."
                                            uiState.activeFilterTab == LibraryFilterTab.CATEGORIES -> "Mở menu 3 chấm trên bất kỳ cuốn sách nào để chọn \"Gắn danh mục\"."
                                            else -> "Chạm dấu + trên góc phải để nhập sách EPUB, PDF hoặc TXT."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tone.inkSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        val rows = uiState.pageItems.chunked(columns)
                        items(
                            count = rows.size,
                            key = { idx -> "row_$idx" }
                        ) { rowIndex ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val rowBooks = rows[rowIndex]
                                rowBooks.forEach { book ->
                                    val assignedIds = uiState.bookCategoryMap[book.id].orEmpty()
                                    val assignedCategories = uiState.categories.filter { it.id in assignedIds }
                                    BookGridCard(
                                        book = book,
                                        assignedCategories = assignedCategories,
                                        modifier = Modifier.weight(1f),
                                        onOpen = { onOpenBook(book.id) },
                                        onAssignCategories = { bookToTagCategory = book },
                                        onMoveFolder = { bookToMove = book },
                                        onDelete = { bookToDelete = book }
                                    )
                                }
                                repeat(columns - rowBooks.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // Pagination Bar (right above Support Links)
                    item(key = "pagination") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onGoToPage(uiState.currentPage - 1) },
                                enabled = uiState.currentPage > 0,
                                modifier = Modifier.testTag("pagination_prev")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Trang trước",
                                    tint = if (uiState.currentPage > 0) tone.inkPrimary else tone.hairline
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = tone.surfaceElevated,
                                border = BorderStroke(1.dp, tone.hairline)
                            ) {
                                Text(
                                    text = "Trang ${uiState.currentPage + 1} / ${uiState.totalPages}  (${uiState.totalFilteredCount} sách)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tone.inkPrimary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            IconButton(
                                onClick = { onGoToPage(uiState.currentPage + 1) },
                                enabled = uiState.currentPage < uiState.totalPages - 1,
                                modifier = Modifier.testTag("pagination_next")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Trang sau",
                                    tint = if (uiState.currentPage < uiState.totalPages - 1) tone.inkPrimary else tone.hairline
                                )
                            }
                        }
                    }
                }

                // Google Drive section (shows books in the Drive folder NOT yet downloaded to device)
                if (driveViewModel != null) {
                    item(key = "home_drive_section_item") {
                        LibraryDriveSection(
                            viewModel = driveViewModel,
                            columns = columns,
                            onOpenSettings = { showSettingsSheet = true }
                        )
                    }
                }

                // Support / Donate / Affiliate links (policy-safe external Intent.ACTION_VIEW)
                item(key = "support_links") {
                    HorizontalDivider(color = tone.hairline)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ủng hộ & Liên kết ngoài",
                            style = MaterialTheme.typography.titleSmall,
                            color = tone.inkSecondary
                        )
                        TextButton(
                            onClick = { showAddLinkDialog = true },
                            modifier = Modifier.testTag("add_support_link_button")
                        ) {
                            Text(
                                text = "+ Thêm liên kết",
                                style = MaterialTheme.typography.labelMedium,
                                color = tone.inkPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    // Primary Donate cards: PayPal + Bank QR Page
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tone.surfaceElevated,
                            border = BorderStroke(1.dp, tone.inkPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .testTag("donate_paypal_card")
                                .clickable { showPayPalDialog = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Payments,
                                    contentDescription = null,
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Donate via PayPal",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = tone.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = BundledLibrary.PAYPAL_DONATE_EMAIL,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tone.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tone.surfaceElevated,
                            border = BorderStroke(1.dp, tone.hairline),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .testTag("open_bank_qr_card")
                                .clickable(onClick = onOpenBankQr)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = null,
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "QR Ngân hàng",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = tone.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${BundledLibrary.BANK_NAME} • ${BundledLibrary.BANK_ACCOUNT_NUMBER}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tone.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    val extraLinks = uiState.supportLinks.filterNot {
                        it.id == BundledLibrary.LEGACY_COFFEE_LINK_ID ||
                            it.id == BundledLibrary.PAYPAL_SUPPORT_LINK_ID ||
                            it.url.contains("buymeacoffee.com", ignoreCase = true)
                    }
                    if (extraLinks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            extraLinks.forEach { link ->
                                SupportLinkChip(
                                    link = link,
                                    onOpen = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                                            context.startActivity(intent)
                                        }
                                    },
                                    onDelete = { onDeleteSupportLink(link.id) }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showSettingsSheet) {
        EInkSettingsSheet(
            settings = settings,
            ambientLight = ambientLight,
            showReaderControls = false,
            onUpdate = onUpdateSettings,
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onConfirm = { name ->
                onCreateFolder(name)
                showCreateFolderDialog = false
            },
            onDismiss = { showCreateFolderDialog = false }
        )
    }

    if (showAddLinkDialog) {
        AddSupportLinkDialog(
            onConfirm = { label, url, platform ->
                onAddSupportLink(label, url, platform)
                showAddLinkDialog = false
            },
            onDismiss = { showAddLinkDialog = false }
        )
    }

    if (showPayPalDialog) {
        var copiedPayPal by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showPayPalDialog = false },
            containerColor = tone.paperBase,
            titleContentColor = tone.inkPrimary,
            textContentColor = tone.inkPrimary,
            title = {
                Text("Donate via PayPal")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Bạn có thể ủng hộ phát triển Moon-Ink qua địa chỉ PayPal:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tone.inkSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = tone.surfaceElevated,
                        border = BorderStroke(1.dp, tone.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = BundledLibrary.PAYPAL_DONATE_EMAIL,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tone.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(
                                        ClipData.newPlainText("PayPal", BundledLibrary.PAYPAL_DONATE_EMAIL)
                                    )
                                    copiedPayPal = true
                                },
                                modifier = Modifier.testTag("dialog_copy_paypal_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Sao chép địa chỉ PayPal",
                                    tint = tone.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (copiedPayPal) {
                        Text(
                            text = "Đã sao chép địa chỉ ${BundledLibrary.PAYPAL_DONATE_EMAIL}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tone.inkSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showPayPalDialog = false
                            onOpenBankQr()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dialog_switch_to_bank_qr_button"),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, tone.hairline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = null,
                            tint = tone.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Xem mã QR ngân hàng (${BundledLibrary.BANK_NAME})",
                            color = tone.inkPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPayPalDialog = false
                        runCatching {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(BundledLibrary.PAYPAL_DONATE_URL)
                            )
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.testTag("dialog_open_paypal_button")
                ) {
                    Text("Mở PayPal", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPayPalDialog = false }) {
                    Text("Đóng", color = tone.inkSecondary)
                }
            }
        )
    }

    bookToMove?.let { targetBook ->
        MoveFolderDialog(
            bookTitle = targetBook.title,
            currentFolderId = targetBook.folderId,
            folders = uiState.folders,
            onSelectFolder = { folderId ->
                onMoveBookToFolder(targetBook.id, folderId)
                bookToMove = null
            },
            onDismiss = { bookToMove = null }
        )
    }

    bookToDelete?.let { targetBook ->
        AlertDialog(
            onDismissRequest = { bookToDelete = null },
            containerColor = tone.paperBase,
            titleContentColor = tone.inkPrimary,
            textContentColor = tone.inkSecondary,
            title = { Text("Xóa sách khỏi thư viện?") },
            text = { Text("Bạn muốn xóa \"${targetBook.title}\"? Dấu trang liên quan cũng sẽ bị xóa.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteBook(targetBook)
                        bookToDelete = null
                    }
                ) {
                    Text("Xóa sách", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { bookToDelete = null }) {
                    Text("Hủy", color = tone.inkSecondary)
                }
            }
        )
    }

    if (showCategoryEditor) {
        CategoryEditorDialog(
            initialCategory = categoryToEdit,
            onConfirm = { name, iconId ->
                val editing = categoryToEdit
                if (editing == null) {
                    onCreateCategory(name, iconId)
                } else {
                    onUpdateCategory(editing, name, iconId)
                }
                showCategoryEditor = false
                categoryToEdit = null
            },
            onDismiss = {
                showCategoryEditor = false
                categoryToEdit = null
            }
        )
    }

    bookToTagCategory?.let { targetBook ->
        AssignBookCategoriesDialog(
            bookTitle = targetBook.title,
            categories = uiState.categories,
            assignedCategoryIds = uiState.bookCategoryMap[targetBook.id].orEmpty(),
            onToggleCategory = { categoryId, assigned ->
                onToggleBookCategory(targetBook.id, categoryId, assigned)
            },
            onCreateNewCategory = {
                categoryToEdit = null
                showCategoryEditor = true
            },
            onDismiss = { bookToTagCategory = null }
        )
    }

    categoryToDelete?.let { targetCat ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            containerColor = tone.paperBase,
            titleContentColor = tone.inkPrimary,
            textContentColor = tone.inkSecondary,
            title = { Text("Xóa danh mục?") },
            text = { Text("Bạn muốn xóa danh mục \"${targetCat.name}\"? Sách bên trong vẫn được giữ lại.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCategory(targetCat)
                        categoryToDelete = null
                    }
                ) {
                    Text("Xóa", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Hủy", color = tone.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun BookGridCard(
    book: BookEntity,
    assignedCategories: List<CategoryEntity>,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onAssignCategories: () -> Unit,
    onMoveFolder: () -> Unit,
    onDelete: () -> Unit
) {
    val tone = LocalEInkTone.current
    var menuExpanded by remember { mutableStateOf(false) }

    val grayscaleFilter = remember {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

    val coverResId = remember(book.coverDrawableName) {
        when (book.coverDrawableName) {
            "img_cover_ink_mountain_1797695275327" -> R.drawable.img_cover_ink_mountain_1797695275327
            "img_cover_lantern_scholar_1797695276106" -> R.drawable.img_cover_lantern_scholar_1797695276106
            "img_cover_compass_stars_1797695275304" -> R.drawable.img_cover_compass_stars_1797695275304
            else -> null
        }
    }
    val localCoverBitmap = rememberCachedCoverBitmap(if (coverResId == null) book.coverPath else null)

    Surface(
        modifier = modifier
            .testTag("book_card_${book.id}")
            .clickable(onClick = onOpen),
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
                if (coverResId != null) {
                    Image(
                        painter = painterResource(id = coverResId),
                        contentDescription = book.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = grayscaleFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (localCoverBitmap != null) {
                    Image(
                        bitmap = localCoverBitmap.asImageBitmap(),
                        contentDescription = book.title,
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
                        Text(
                            text = book.format.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = tone.inkSecondary
                        )
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = tone.inkPrimary,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = book.author,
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
                        text = if (book.isBundled) "MẪU" else book.format.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.inkPrimary,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = book.author,
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("book_menu_${book.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Tùy chọn sách ${book.title}",
                                tint = tone.inkSecondary
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            modifier = Modifier.background(tone.paperBase)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Gắn danh mục", color = tone.inkPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Label, contentDescription = null, tint = tone.inkPrimary)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onAssignCategories()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Chuyển thư mục", color = tone.inkPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Filled.DriveFileMove, contentDescription = null, tint = tone.inkPrimary)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onMoveFolder()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Xóa sách", color = tone.inkPrimary) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Delete, contentDescription = null, tint = tone.inkPrimary)
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }

                // Compact cute monochrome pixel category badges
                if (assignedCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        assignedCategories.take(3).forEach { cat ->
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(tone.paperBase, RoundedCornerShape(2.dp))
                                    .border(0.5.dp, tone.hairline, RoundedCornerShape(2.dp))
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                PixelIconCanvas(
                                    iconId = cat.iconId,
                                    inkColor = tone.inkPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (assignedCategories.size > 3) {
                            Text(
                                text = "+${assignedCategories.size - 3}",
                                style = MaterialTheme.typography.labelSmall,
                                color = tone.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Monochrome hairline progress bar
                val pct = (book.progressFraction * 100).roundToInt().coerceIn(0, 100)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(tone.hairline)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(book.progressFraction.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(tone.inkPrimary)
                        )
                    }
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.inkSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val tone = LocalEInkTone.current
    Surface(
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        color = if (selected) tone.inkPrimary else tone.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) tone.paperBase else tone.inkPrimary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun FilterModeTabChip(
    label: String,
    icon: @Composable () -> Unit,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tone = LocalEInkTone.current
    Surface(
        modifier = modifier
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        color = if (selected) tone.inkPrimary else tone.surfaceElevated,
        border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            icon()
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) tone.paperBase else tone.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryFolderCard(
    category: CategoryEntity,
    bookCount: Int,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tone = LocalEInkTone.current
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .testTag("category_folder_${category.id}")
            .clickable(onClick = onOpen)
    ) {
        // Folder top tab ear silhouette
        Row(verticalAlignment = Alignment.Bottom) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(10.dp)
                    .background(
                        color = tone.surfaceElevated,
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 6.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = tone.inkPrimary,
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 6.dp)
                    )
            )
            Spacer(modifier = Modifier.weight(1f))
        }
        // Main folder body
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
            color = tone.surfaceElevated,
            border = BorderStroke(1.dp, tone.inkPrimary)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 2.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(tone.paperBase, RoundedCornerShape(4.dp))
                        .border(1.dp, tone.hairline, RoundedCornerShape(4.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PixelIconCanvas(
                        iconId = category.iconId,
                        inkColor = tone.inkPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tone.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$bookCount cuốn",
                        style = MaterialTheme.typography.bodySmall,
                        color = tone.inkSecondary,
                        maxLines = 1
                    )
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("category_menu_${category.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Tùy chọn danh mục ${category.name}",
                            tint = tone.inkSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(tone.paperBase)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sửa tên / icon", color = tone.inkPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.Edit, contentDescription = null, tint = tone.inkPrimary)
                            },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Xóa danh mục", color = tone.inkPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = tone.inkPrimary)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportLinkChip(
    link: SupportLinkEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val tone = LocalEInkTone.current
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = tone.surfaceElevated,
        border = BorderStroke(1.dp, tone.hairline),
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.OpenInNew,
                contentDescription = null,
                tint = tone.inkSecondary,
                modifier = Modifier.size(14.dp)
            )
            Column {
                Text(
                    text = link.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tone.inkPrimary,
                    maxLines = 1
                )
                Text(
                    text = link.platform,
                    style = MaterialTheme.typography.labelSmall,
                    color = tone.inkSecondary,
                    maxLines = 1
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Xóa liên kết ${link.label}",
                    tint = tone.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = { Text("Tạo thư mục mới") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Ví dụ: Văn học, Triết học") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = tone.inkPrimary,
                    unfocusedBorderColor = tone.hairline,
                    focusedTextColor = tone.inkPrimary,
                    unfocusedTextColor = tone.inkPrimary
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text("Tạo", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = tone.inkSecondary)
            }
        }
    )
}

@Composable
private fun MoveFolderDialog(
    bookTitle: String,
    currentFolderId: String?,
    folders: List<FolderEntity>,
    onSelectFolder: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = { Text("Di chuyển \"$bookTitle\"", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSelectFolder(null) },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, if (currentFolderId == null) tone.inkPrimary else tone.hairline)
                ) {
                    Text(
                        text = if (currentFolderId == null) "✓ Không thuộc thư mục" else "Không thuộc thư mục",
                        color = tone.inkPrimary
                    )
                }
                folders.forEach { folder ->
                    OutlinedButton(
                        onClick = { onSelectFolder(folder.id) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, if (currentFolderId == folder.id) tone.inkPrimary else tone.hairline)
                    ) {
                        Text(
                            text = if (currentFolderId == folder.id) "✓ ${folder.name}" else folder.name,
                            color = tone.inkPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Đóng", color = tone.inkSecondary)
            }
        }
    )
}

@Composable
private fun AddSupportLinkDialog(
    onConfirm: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    var label by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var platform by remember { mutableStateOf("Donate") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = { Text("Thêm liên kết ủng hộ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nhãn hiển thị") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tone.inkPrimary,
                        unfocusedBorderColor = tone.hairline,
                        focusedTextColor = tone.inkPrimary,
                        unfocusedTextColor = tone.inkPrimary
                    )
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Đường dẫn (URL)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tone.inkPrimary,
                        unfocusedBorderColor = tone.hairline,
                        focusedTextColor = tone.inkPrimary,
                        unfocusedTextColor = tone.inkPrimary
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Shopee", "Donate", "Affiliate").forEach { option ->
                        val selected = platform == option
                        Surface(
                            modifier = Modifier.clickable { platform = option },
                            shape = RoundedCornerShape(4.dp),
                            color = if (selected) tone.inkPrimary else tone.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) tone.inkPrimary else tone.hairline)
                        ) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) tone.paperBase else tone.inkPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(label, url, platform) },
                enabled = label.isNotBlank() && url.isNotBlank()
            ) {
                Text("Lưu", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy", color = tone.inkSecondary)
            }
        }
    )
}
