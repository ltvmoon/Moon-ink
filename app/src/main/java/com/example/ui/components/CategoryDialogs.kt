package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategoryEntity
import com.example.ui.theme.LocalEInkTone

@Composable
fun CategoryEditorDialog(
    initialCategory: CategoryEntity? = null,
    onConfirm: (name: String, iconId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current
    var name by remember(initialCategory) { mutableStateOf(initialCategory?.name.orEmpty()) }
    var selectedIconId by remember(initialCategory) {
        mutableStateOf(initialCategory?.iconId ?: PixelCategoryIcon.BOW.id)
    }

    val selectedIcon = remember(selectedIconId) { PixelCategoryIcon.fromId(selectedIconId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = {
            Text(
                text = if (initialCategory == null) "Tạo danh mục mới" else "Sửa danh mục",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Live preview row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tone.surfaceElevated, RoundedCornerShape(4.dp))
                        .border(1.dp, tone.hairline, RoundedCornerShape(4.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(tone.paperBase, RoundedCornerShape(4.dp))
                            .border(1.dp, tone.inkPrimary, RoundedCornerShape(4.dp))
                            .padding(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PixelIconCanvas(
                            iconId = selectedIconId,
                            inkColor = tone.inkPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name.ifBlank { "Tên danh mục" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Biểu tượng: ${selectedIcon.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = tone.inkSecondary
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên danh mục") },
                    placeholder = { Text("Ví dụ: Tiểu thuyết, Yêu thích, Kiến trúc") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tone.inkPrimary,
                        unfocusedBorderColor = tone.hairline,
                        focusedTextColor = tone.inkPrimary,
                        unfocusedTextColor = tone.inkPrimary,
                        cursorColor = tone.inkPrimary
                    )
                )

                Text(
                    text = "Chọn icon pixel (${PixelCategoryIcon.entries.size} mẫu trắng đen)",
                    style = MaterialTheme.typography.labelLarge,
                    color = tone.inkSecondary
                )

                // Scrollable 5-column grid of all 30 pixel icons
                val rows = remember { PixelCategoryIcon.entries.chunked(5) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .background(tone.surfaceElevated, RoundedCornerShape(4.dp))
                        .border(1.dp, tone.hairline, RoundedCornerShape(4.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rows.forEach { rowIcons ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowIcons.forEach { icon ->
                                val selected = icon.id == selectedIconId
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("category_icon_${icon.id}")
                                        .background(
                                            color = if (selected) tone.inkPrimary else tone.paperBase,
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) tone.inkPrimary else tone.hairline,
                                            shape = RoundedCornerShape(4.dp)
                                        )
                                        .clickable { selectedIconId = icon.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    PixelIconCanvas(
                                        iconId = icon.id,
                                        inkColor = if (selected) tone.paperBase else tone.inkPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            repeat(5 - rowIcons.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name.trim(), selectedIconId) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_category_button")
            ) {
                Text(
                    text = if (initialCategory == null) "Tạo" else "Lưu",
                    color = tone.inkPrimary,
                    fontWeight = FontWeight.SemiBold
                )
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
fun AssignBookCategoriesDialog(
    bookTitle: String,
    categories: List<CategoryEntity>,
    assignedCategoryIds: Set<String>,
    onToggleCategory: (categoryId: String, assigned: Boolean) -> Unit,
    onCreateNewCategory: () -> Unit,
    onDismiss: () -> Unit
) {
    val tone = LocalEInkTone.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = tone.paperBase,
        titleContentColor = tone.inkPrimary,
        title = {
            Text(
                text = "Gắn danh mục",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = bookTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (categories.isEmpty()) {
                    Text(
                        text = "Chưa có danh mục nào. Hãy tạo danh mục đầu tiên bên dưới.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = tone.inkSecondary
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { category ->
                            val isAssigned = category.id in assignedCategoryIds
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assign_cat_${category.id}")
                                    .clickable { onToggleCategory(category.id, !isAssigned) },
                                shape = RoundedCornerShape(4.dp),
                                color = if (isAssigned) tone.surfaceElevated else tone.paperBase,
                                border = BorderStroke(
                                    width = if (isAssigned) 1.5.dp else 1.dp,
                                    color = if (isAssigned) tone.inkPrimary else tone.hairline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    PixelIconCanvas(
                                        iconId = category.iconId,
                                        inkColor = tone.inkPrimary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isAssigned) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = tone.inkPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isAssigned) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Đã gắn",
                                            tint = tone.inkPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onCreateNewCategory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_create_category_button"),
                    border = BorderStroke(1.dp, tone.inkPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = tone.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tạo danh mục mới",
                        style = MaterialTheme.typography.labelLarge,
                        color = tone.inkPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Xong", color = tone.inkPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}
