package com.example.truyenhay.ui.home

import androidx.lifecycle.*
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.ui.base.UiState
import kotlinx.coroutines.launch

class HomeViewModel(private val repository: StoryRepository) : ViewModel() {

    private val _homeStories = MutableLiveData<UiState<List<Story>>>()
    val homeStories: LiveData<UiState<List<Story>>> = _homeStories

    private val _vietnameseSuggestions = MutableLiveData<UiState<List<Story>>>()
    val vietnameseSuggestions: LiveData<UiState<List<Story>>> = _vietnameseSuggestions

    private val _recentHistory = MutableLiveData<List<Story>>()
    val recentHistory: LiveData<List<Story>> = _recentHistory

    fun fetchHomeStories() {
        _homeStories.value = UiState.Loading
        repository.getHomeStories { result ->
            result.onSuccess { stories ->
                if (stories.isEmpty()) {
                    _homeStories.postValue(UiState.Empty)
                } else {
                    _homeStories.postValue(UiState.Success(stories))
                }
            }.onFailure { t ->
                _homeStories.postValue(UiState.Error(t.message ?: "Unknown error"))
            }
        }
    }

    fun fetchVietnameseSuggestions() {
        _vietnameseSuggestions.value = UiState.Loading
        repository.searchWikisourceStories("Truyện Kiều") { result ->
            result.onSuccess { stories ->
                if (stories.isEmpty()) {
                    _vietnameseSuggestions.postValue(UiState.Empty)
                } else {
                    _vietnameseSuggestions.postValue(UiState.Success(stories))
                }
            }.onFailure { t ->
                _vietnameseSuggestions.postValue(UiState.Error(t.message ?: "Unknown error"))
            }
        }
    }

    fun fetchRecentHistory(userId: String?) {
        if (userId == null) {
            _recentHistory.postValue(emptyList())
            return
        }
        viewModelScope.launch {
            try {
                val history = repository.getRecentHistory(userId)
                _recentHistory.postValue(history)
            } catch (e: Exception) {
                _recentHistory.postValue(emptyList())
            }
        }
    }
}

class HomeViewModelFactory(private val repository: StoryRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HomeViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
