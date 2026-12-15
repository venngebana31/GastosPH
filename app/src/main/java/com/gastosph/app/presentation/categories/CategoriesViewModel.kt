package com.gastosph.app.presentation.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gastosph.app.domain.model.Category
import com.gastosph.app.domain.model.CategoryKind
import com.gastosph.app.domain.usecase.DeleteCategoryUseCase
import com.gastosph.app.domain.usecase.DomainResult
import com.gastosph.app.domain.usecase.ObserveCategoriesUseCase
import com.gastosph.app.domain.usecase.SaveCategoryUseCase
import com.gastosph.app.domain.usecase.SetCategoryArchivedUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryEditorState(
    val editingCategoryId: Long? = null,
    val name: String = "",
    val kind: CategoryKind = CategoryKind.EXPENSE,
    val errorMessage: String? = null,
    val isSaving: Boolean = false,
)

data class CategoriesUiState(
    val isLoading: Boolean = true,
    val selectedKind: CategoryKind = CategoryKind.EXPENSE,
    val activeCategories: List<Category> = emptyList(),
    val archivedCategories: List<Category> = emptyList(),
    val editor: CategoryEditorState? = null,
    val pendingDeleteCategory: Category? = null,
    val feedbackMessage: String? = null,
)

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    observeCategories: ObserveCategoriesUseCase,
    private val saveCategory: SaveCategoryUseCase,
    private val setCategoryArchived: SetCategoryArchivedUseCase,
    private val deleteCategory: DeleteCategoryUseCase,
) : ViewModel() {

    private val localState = MutableStateFlow(LocalState())

    val uiState: StateFlow<CategoriesUiState> = combine(
        observeCategories(includeArchived = true),
        localState,
    ) { allCategories, local ->
        val filtered = allCategories.filter { it.kind == local.selectedKind }
        CategoriesUiState(
            isLoading = false,
            selectedKind = local.selectedKind,
            activeCategories = filtered.filterNot { it.isArchived },
            archivedCategories = filtered.filter { it.isArchived },
            editor = local.editor,
            pendingDeleteCategory = local.pendingDeleteCategory,
            feedbackMessage = local.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CategoriesUiState(),
    )

    fun selectKind(kind: CategoryKind) {
        localState.update { it.copy(selectedKind = kind) }
    }

    fun openCreateDialog() {
        localState.update {
            it.copy(
                editor = CategoryEditorState(kind = it.selectedKind),
                feedbackMessage = null,
            )
        }
    }

    fun openEditDialog(category: Category) {
        localState.update {
            it.copy(
                editor = CategoryEditorState(
                    editingCategoryId = category.id,
                    name = category.name,
                    kind = category.kind,
                ),
                feedbackMessage = null,
            )
        }
    }

    fun updateEditorName(name: String) {
        localState.update { state ->
            val current = state.editor ?: return@update state
            state.copy(editor = current.copy(name = name, errorMessage = null))
        }
    }

    fun dismissEditor() {
        localState.update { it.copy(editor = null) }
    }

    fun submitEditor() {
        val form = localState.value.editor ?: return
        viewModelScope.launch {
            localState.update { it.copy(editor = form.copy(isSaving = true, errorMessage = null)) }
            when (
                val result = saveCategory(
                    categoryId = form.editingCategoryId,
                    name = form.name,
                    kind = form.kind,
                )
            ) {
                is DomainResult.Success -> localState.update {
                    it.copy(
                        editor = null,
                        feedbackMessage = if (form.editingCategoryId == null) "Category created." else "Category updated.",
                    )
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(editor = form.copy(isSaving = false, errorMessage = result.message))
                }
            }
        }
    }

    fun archiveCategory(category: Category, archive: Boolean) {
        viewModelScope.launch {
            setCategoryArchived(category.id, archive)
            localState.update {
                it.copy(feedbackMessage = if (archive) "Category archived." else "Category restored.")
            }
        }
    }

    fun requestDeleteCategory(category: Category) {
        localState.update { it.copy(pendingDeleteCategory = category) }
    }

    fun dismissDeleteDialog() {
        localState.update { it.copy(pendingDeleteCategory = null) }
    }

    fun confirmDeleteCategory() {
        val target = localState.value.pendingDeleteCategory ?: return
        viewModelScope.launch {
            localState.update { it.copy(pendingDeleteCategory = null) }
            when (val result = deleteCategory(target.id)) {
                is DomainResult.Success -> localState.update {
                    it.copy(feedbackMessage = "Category deleted.")
                }
                is DomainResult.Failure -> localState.update {
                    it.copy(feedbackMessage = result.message)
                }
            }
        }
    }

    fun clearFeedback() {
        localState.update { it.copy(feedbackMessage = null) }
    }

    private data class LocalState(
        val selectedKind: CategoryKind = CategoryKind.EXPENSE,
        val editor: CategoryEditorState? = null,
        val pendingDeleteCategory: Category? = null,
        val feedbackMessage: String? = null,
    )
}
