package io.github.cyberseclab.geovault.ui.screens.taxonomy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.cyberseclab.geovault.data.repository.PlacesRepository
import io.github.cyberseclab.geovault.domain.model.Category
import io.github.cyberseclab.geovault.domain.model.Tag
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesTagsViewModel @Inject constructor(
    private val placesRepository: PlacesRepository,
) : ViewModel() {

    val categories: StateFlow<List<Category>> = placesRepository.categories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<Tag>> = placesRepository.tags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            placesRepository.ensureBuiltInCategories()
        }
    }

    fun addCategory(name: String) {
        viewModelScope.launch {
            placesRepository.addCustomCategory(name)
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            placesRepository.deleteCustomCategory(categoryId)
        }
    }

    fun moveCategoryUp(categoryId: String) {
        viewModelScope.launch {
            placesRepository.moveCategoryUp(categoryId)
        }
    }

    fun moveCategoryDown(categoryId: String) {
        viewModelScope.launch {
            placesRepository.moveCategoryDown(categoryId)
        }
    }

    fun moveCategoryToTop(categoryId: String) {
        viewModelScope.launch {
            placesRepository.moveCategoryToTop(categoryId)
        }
    }

    fun addTag(name: String) {
        viewModelScope.launch {
            placesRepository.createTag(name)
        }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            placesRepository.deleteTag(tagId)
        }
    }
}
