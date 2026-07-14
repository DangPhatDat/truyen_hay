package com.example.truyenhay.ui.search

import androidx.lifecycle.*
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.ui.base.UiState

class SearchViewModel(private val repository: StoryRepository) : ViewModel() {

    private val _searchResults = MutableLiveData<UiState<List<Story>>>()
    val searchResults: LiveData<UiState<List<Story>>> = _searchResults

    private val _discoveryResults = MutableLiveData<UiState<List<Story>>>()
    val discoveryResults: LiveData<UiState<List<Story>>> = _discoveryResults

    private var currentQuery = ""
    private var currentSourceId = -1
    private var currentPage = 1
    private var isLastPage = false
    private var isLoadingMore = false
    private val allResults = mutableListOf<Story>()

    fun search(query: String, sourceId: Int = -1, forceNew: Boolean = true) {
        if (forceNew) {
            currentQuery = query
            currentSourceId = sourceId
            currentPage = 1
            isLastPage = false
            allResults.clear()
            _searchResults.value = UiState.Loading
        } else {
            // Wikisource doesn't support pagination in this repo implementation, 
            if (isLastPage || isLoadingMore || currentSourceId == com.example.truyenhay.R.id.chip_wikisource) return
            isLoadingMore = true
        }

        when (currentSourceId) {
            com.example.truyenhay.R.id.chip_wikisource -> {
                searchWikisource(currentQuery)
            }
            com.example.truyenhay.R.id.chip_gutendex -> {
                searchGutendex(currentQuery, currentPage)
            }
            com.example.truyenhay.R.id.chip_all -> {
                searchAll(currentQuery, currentPage)
            }
            else -> {
                // Default to all
                searchAll(currentQuery, currentPage)
            }
        }
    }

    private fun searchAll(query: String, page: Int) {
        var gutendexDone = false
        var wikisourceDone = page > 1 // Only search Wikisource on the first page
        val combinedResults = mutableListOf<Story>()
        var errorOccurred = false
        var errorMessage = ""

        fun checkAndPost() {
            if (gutendexDone && wikisourceDone) {
                isLoadingMore = false
                if (combinedResults.isEmpty() && page == 1) {
                    if (errorOccurred) _searchResults.postValue(UiState.Error(errorMessage))
                    else _searchResults.postValue(UiState.Empty)
                } else if (combinedResults.isEmpty() && page > 1) {
                    isLastPage = true
                    _searchResults.postValue(UiState.Success(allResults.toList()))
                } else {
                    allResults.addAll(combinedResults)
                    currentPage++
                    _searchResults.postValue(UiState.Success(allResults.toList()))
                }
            }
        }

        repository.searchGutendexStories(query, page) { result ->
            gutendexDone = true
            result.onSuccess { combinedResults.addAll(it) }
                .onFailure { 
                    errorOccurred = true
                    errorMessage = it.message ?: "Gutendex error"
                }
            checkAndPost()
        }

        if (page == 1) {
            repository.searchWikisourceStories(query) { result ->
                wikisourceDone = true
                result.onSuccess { combinedResults.addAll(it) }
                    .onFailure { 
                        errorOccurred = true
                        errorMessage = it.message ?: "Wikisource error"
                    }
                checkAndPost()
            }
        } else {
            checkAndPost()
        }
    }

    private fun searchGutendex(query: String, page: Int) {
        repository.searchGutendexStories(query, page) { result ->
            isLoadingMore = false
            result.onSuccess { stories ->
                if (stories.isEmpty()) {
                    if (page == 1) {
                        _searchResults.postValue(UiState.Empty)
                    } else {
                        isLastPage = true
                        _searchResults.postValue(UiState.Success(allResults.toList()))
                    }
                } else {
                    allResults.addAll(stories)
                    currentPage++
                    _searchResults.postValue(UiState.Success(allResults.toList()))
                }
            }.onFailure { t ->
                if (page == 1) {
                    _searchResults.postValue(UiState.Error(t.message ?: "Unknown error"))
                } else {
                    isLastPage = true
                    _searchResults.postValue(UiState.Success(allResults.toList()))
                }
            }
        }
    }

    private fun searchWikisource(query: String) {
        repository.searchWikisourceStories(query) { result ->
            result.onSuccess { stories ->
                if (stories.isEmpty()) {
                    _searchResults.postValue(UiState.Empty)
                } else {
                    _searchResults.postValue(UiState.Success(stories))
                }
            }.onFailure { t ->
                _searchResults.postValue(UiState.Error(t.message ?: "Unknown error"))
            }
        }
    }

    fun loadMore() {
        if (currentSourceId != com.example.truyenhay.R.id.chip_wikisource) {
            search(currentQuery, currentSourceId, false)
        }
    }

    fun loadDiscoverySuggestions(sourceId: Int = -1) {
        _discoveryResults.value = UiState.Loading
        
        when (sourceId) {
            com.example.truyenhay.R.id.chip_wikisource -> {
                repository.searchWikisourceStories("Truyện") { result ->
                    result.onSuccess { stories ->
                        _discoveryResults.postValue(if (stories.isEmpty()) UiState.Empty else UiState.Success(stories))
                    }.onFailure { t ->
                        _discoveryResults.postValue(UiState.Error(t.message ?: "Unknown error"))
                    }
                }
            }
            com.example.truyenhay.R.id.chip_gutendex -> {
                repository.searchGutendexStories("popular", 1) { result ->
                    result.onSuccess { stories ->
                        _discoveryResults.postValue(if (stories.isEmpty()) UiState.Empty else UiState.Success(stories))
                    }.onFailure { t ->
                        _discoveryResults.postValue(UiState.Error(t.message ?: "Unknown error"))
                    }
                }
            }
            else -> {
                // Combined for "All"
                var gutendexStories: List<Story>? = null
                var wikisourceStories: List<Story>? = null
                
                fun checkAndPost() {
                    if (gutendexStories != null && wikisourceStories != null) {
                        val combined = gutendexStories!! + wikisourceStories!!
                        _discoveryResults.postValue(if (combined.isEmpty()) UiState.Empty else UiState.Success(combined))
                    }
                }

                repository.searchGutendexStories("popular", 1) { result ->
                    gutendexStories = result.getOrDefault(emptyList())
                    checkAndPost()
                }
                repository.searchWikisourceStories("Truyện") { result ->
                    wikisourceStories = result.getOrDefault(emptyList())
                    checkAndPost()
                }
            }
        }
    }
}

class SearchViewModelFactory(private val repository: StoryRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SearchViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SearchViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
