package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.ui.components.AvailableColorKeys
import com.example.ui.components.AvailableIconKeys
import com.example.ui.components.VaultCard
import com.example.ui.components.colorForKey
import com.example.ui.components.frostedBackdrop
import com.example.ui.components.iconForKey
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onArchive: (String, Boolean) -> Unit,
    onMerge: (fromId: String, targetId: String) -> Unit,
    onDeleteWithReassign: (id: String, targetId: String) -> Unit
) {
    val ext = ExpenseTheme.extended
    var editingCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingCat by remember { mutableStateOf<CategoryEntity?>(null) }
    var mergingCat by remember { mutableStateOf<CategoryEntity?>(null) }

    val topCats = remember(state.categories) { state.categories.filter { it.parentCategoryId == null } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCreate = true },
                        modifier = Modifier.testTag("add_category_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add category")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .frostedBackdrop(
                    baseColor = MaterialTheme.colorScheme.background,
                    mintGlow = ExpenseTheme.extended.backdropGlowMint,
                    iceGlow = ExpenseTheme.extended.backdropGlowIce,
                    violetGlow = ExpenseTheme.extended.backdropGlowViolet
                )
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(topCats, key = { it.id }) { cat ->
                val subs = state.categories.filter { it.parentCategoryId == cat.id }
                val cColor = colorForKey(cat.colorKey)
                val txnCount = state.transactions.count { it.categoryId == cat.id }

                VaultCard(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(cColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(iconForKey(cat.iconKey), null, tint = cColor, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                cat.name + if (cat.isArchived) " (Archived)" else "",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "$txnCount txns • ${subs.size} subcategories",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editingCat = cat }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                        }
                        IconButton(onClick = { mergingCat = cat }) {
                            Icon(Icons.Rounded.MergeType, contentDescription = "Merge category")
                        }
                        IconButton(onClick = { onArchive(cat.id, !cat.isArchived) }) {
                            Icon(
                                if (cat.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = if (cat.isArchived) "Unarchive" else "Archive"
                            )
                        }
                        IconButton(onClick = { deletingCat = cat }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.expense)
                        }
                    }
                    if (subs.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            subs.forEach { s ->
                                FilterChip(
                                    selected = false,
                                    onClick = { editingCat = s },
                                    label = { Text(s.name + if (s.isArchived) " (Archived)" else "") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editingCat != null) {
        val target = editingCat
        var name by remember(target) { mutableStateOf(target?.name.orEmpty()) }
        var colorKey by remember(target) { mutableStateOf(target?.colorKey ?: "emerald") }
        var iconKey by remember(target) { mutableStateOf(target?.iconKey ?: "category") }
        var parentId by remember(target) { mutableStateOf(target?.parentCategoryId) }

        AlertDialog(
            onDismissRequest = { showCreate = false; editingCat = null },
            title = { Text(if (target == null) "New category" else "Edit category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Category name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Parent (optional subcategory)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = parentId == null, onClick = { parentId = null }, label = { Text("Top-level") })
                        topCats.filter { it.id != target?.id && !it.isArchived }.take(5).forEach { p ->
                            FilterChip(selected = parentId == p.id, onClick = { parentId = p.id }, label = { Text(p.name) })
                        }
                    }
                    Text("Color", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvailableColorKeys.take(8).forEach { ck ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(colorForKey(ck))
                                    .clickable { colorKey = ck }
                            )
                        }
                    }
                    Text("Icon", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AvailableIconKeys.take(8).forEach { ik ->
                            IconButton(onClick = { iconKey = ik }) {
                                Icon(
                                    iconForKey(ik),
                                    contentDescription = ik,
                                    tint = if (iconKey == ik) colorForKey(colorKey) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        val saved = target?.copy(
                            name = name.trim(),
                            colorKey = colorKey,
                            iconKey = iconKey,
                            parentCategoryId = parentId
                        ) ?: CategoryEntity(
                            id = "cat_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            parentCategoryId = parentId,
                            iconKey = iconKey,
                            colorKey = colorKey,
                            sortOrder = state.categories.size + 1,
                            isSystemDefault = false
                        )
                        onSaveCategory(saved)
                        showCreate = false
                        editingCat = null
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false; editingCat = null }) { Text("Cancel") }
            }
        )
    }

    deletingCat?.let { cat ->
        val candidates = topCats.filter { it.id != cat.id && !it.isArchived }
        var reassignId by remember { mutableStateOf(candidates.firstOrNull()?.id ?: "cat_misc") }
        AlertDialog(
            onDismissRequest = { deletingCat = null },
            title = { Text("Delete '${cat.name}'?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Choose where existing transactions should move:")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.take(8).forEach { c ->
                            FilterChip(
                                selected = reassignId == c.id,
                                onClick = { reassignId = c.id },
                                label = { Text(c.name) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onDeleteWithReassign(cat.id, reassignId)
                    deletingCat = null
                }) { Text("Reassign & Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingCat = null }) { Text("Cancel") } }
        )
    }

    mergingCat?.let { cat ->
        val candidates = topCats.filter { it.id != cat.id && !it.isArchived }
        var targetId by remember { mutableStateOf(candidates.firstOrNull()?.id.orEmpty()) }
        AlertDialog(
            onDismissRequest = { mergingCat = null },
            title = { Text("Merge '${cat.name}' into…") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    candidates.take(8).forEach { c ->
                        FilterChip(
                            selected = targetId == c.id,
                            onClick = { targetId = c.id },
                            label = { Text(c.name) }
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (targetId.isNotBlank()) onMerge(cat.id, targetId)
                    mergingCat = null
                }) { Text("Merge") }
            },
            dismissButton = { TextButton(onClick = { mergingCat = null }) { Text("Cancel") } }
        )
    }
}
