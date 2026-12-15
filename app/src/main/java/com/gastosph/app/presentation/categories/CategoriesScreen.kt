package com.gastosph.app.presentation.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gastosph.app.core.designsystem.component.GastosBottomSheet
import com.gastosph.app.core.designsystem.component.GastosCard
import com.gastosph.app.core.designsystem.component.GastosConfirmDialog
import com.gastosph.app.core.designsystem.component.GastosEmptyState
import com.gastosph.app.core.designsystem.component.GastosFloatingActionButton
import com.gastosph.app.core.designsystem.component.GastosLoadingState
import com.gastosph.app.core.designsystem.component.GastosPrimaryButton
import com.gastosph.app.core.designsystem.component.GastosSectionHeader
import com.gastosph.app.core.designsystem.component.GastosTextButton
import com.gastosph.app.core.designsystem.component.GastosTextField
import com.gastosph.app.core.designsystem.component.GastosTopBar
import com.gastosph.app.core.designsystem.icon.GastosIcons
import com.gastosph.app.core.designsystem.theme.GastosTheme
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val spacing = GastosTheme.spacing

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearFeedback()
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            GastosTopBar(
                title = "Categories",
                subtitle = "Separate expense and income categories",
                onNavigateBack = onNavigateBack,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            GastosFloatingActionButton(
                icon = GastosIcons.Add,
                contentDescription = "Add category",
                onClick = viewModel::openCreateDialog,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                CategoryKind.entries.forEach { kind ->
                    FilterChip(
                        selected = state.selectedKind == kind,
                        onClick = { viewModel.selectKind(kind) },
                        label = { Text(kind.displayLabel) },
                    )
                }
            }

            when {
                state.isLoading -> GastosLoadingState()
                state.activeCategories.isEmpty() && state.archivedCategories.isEmpty() -> GastosEmptyState(
                    title = "No categories",
                    description = "Add a custom category to organize your transactions.",
                    icon = GastosIcons.CategoryTag,
                    actionLabel = "Add category",
                    onActionClick = viewModel::openCreateDialog,
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.activeCategories, key = { it.id }) { category ->
                        CategoryItemCard(
                            category = category,
                            onEdit = { viewModel.openEditDialog(category) },
                            onArchiveToggle = { viewModel.archiveCategory(category, true) },
                            onDelete = { viewModel.requestDeleteCategory(category) },
                        )
                    }
                    if (state.archivedCategories.isNotEmpty()) {
                        item(key = "archived_cat_header") {
                            GastosSectionHeader(title = "Archived")
                        }
                        items(state.archivedCategories, key = { it.id }) { category ->
                            CategoryItemCard(
                                category = category,
                                onEdit = { viewModel.openEditDialog(category) },
                                onArchiveToggle = { viewModel.archiveCategory(category, false) },
                                onDelete = { viewModel.requestDeleteCategory(category) },
                            )
                        }
                    }
                }
            }
        }
    }

    state.editor?.let { form ->
        GastosBottomSheet(
            title = if (form.editingCategoryId == null) {
                "New ${form.kind.displayLabel.lowercase()} category"
            } else {
                "Edit category"
            },
            onDismiss = viewModel::dismissEditor,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                GastosTextField(
                    value = form.name,
                    onValueChange = viewModel::updateEditorName,
                    label = "Category name",
                    placeholder = "e.g. Coffee, Side Project",
                    errorText = form.errorMessage,
                )
                GastosPrimaryButton(
                    text = if (form.editingCategoryId == null) "Add category" else "Save changes",
                    onClick = viewModel::submitEditor,
                    isLoading = form.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    state.pendingDeleteCategory?.let { category ->
        GastosConfirmDialog(
            title = "Delete category?",
            message = "Delete \"${category.name}\"? Categories referenced by existing transactions cannot be deleted — archive them instead.",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = viewModel::confirmDeleteCategory,
            onDismiss = viewModel::dismissDeleteDialog,
        )
    }
}

@Composable
private fun CategoryItemCard(
    category: Category,
    onEdit: () -> Unit,
    onArchiveToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    GastosCard(onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (category.isDefault) "Default" else "Custom",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                GastosTextButton(
                    text = if (category.isArchived) "Restore" else "Archive",
                    onClick = onArchiveToggle,
                )
                if (!category.isDefault) {
                    GastosTextButton(text = "Delete", onClick = onDelete)
                }
            }
        }
    }
}
