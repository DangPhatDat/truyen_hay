package com.example.truyenhay.ui.search

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.truyenhay.R
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.FragmentSearchBinding
import com.example.truyenhay.util.NetworkUtils
import com.example.truyenhay.ui.adapter.BookAdapter
import com.example.truyenhay.ui.base.UiState
import com.example.truyenhay.ui.detail.BookDetailActivity

class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!
    private lateinit var bookAdapter: BookAdapter
    private lateinit var discoveryAdapter: BookAdapter

    private val popularKeywords = listOf("Truyện Kiều", "Alice", "Sherlock Holmes", "Lục Vân Tiên", "Romeo", "Fairy Tales")
    private val featuredCategories = listOf("Phiêu lưu", "Văn học Việt Nam", "Trinh thám", "Cổ điển", "Lãng mạn", "Lịch sử")
    
    private val viewModel: SearchViewModel by viewModels {
        SearchViewModelFactory(StoryRepository(requireContext()))
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupRecyclerView()
        setupChips()
        setupSearch()
        observeViewModel()

        checkConnectivity()
        viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)

        binding.layoutEmpty.root.findViewById<View>(R.id.btn_back_to_discovery).setOnClickListener {
            binding.searchView.setQuery("", false)
            binding.rvResults.visibility = View.GONE
            binding.tvResultsTitle.visibility = View.GONE
            binding.nsvSuggestions.visibility = View.VISIBLE
            viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)
        }

        binding.layoutError.root.findViewById<View>(R.id.btn_retry).setOnClickListener {
            val query = binding.searchView.query.toString()
            if (query.isNotBlank()) {
                viewModel.search(query, binding.cgSources.checkedChipId)
            } else {
                viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)
            }
        }

        binding.layoutError.root.findViewById<View>(R.id.btn_error_back).setOnClickListener {
            binding.searchView.setQuery("", false)
            binding.rvResults.visibility = View.GONE
            binding.tvResultsTitle.visibility = View.GONE
            binding.nsvSuggestions.visibility = View.VISIBLE
            viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)
        }
    }


    private fun checkConnectivity() {
        if (!NetworkUtils.isInternetAvailable(requireContext())) {
            binding.searchView.isEnabled = false
            binding.searchView.queryHint = getString(R.string.error_no_internet)
            binding.cgSources.isEnabled = false
            binding.cgPopularKeywords.isEnabled = false
            binding.cgFeaturedCategories.isEnabled = false
            Toast.makeText(requireContext(), getString(R.string.error_no_internet), Toast.LENGTH_LONG).show()
        }
    }

    private fun setupChips() {
        popularKeywords.forEach { keyword ->
            val chip = com.google.android.material.chip.Chip(requireContext()).apply {
                text = keyword
                isCheckable = false
                setOnClickListener {
                    binding.searchView.setQuery(keyword, true)
                }
            }
            binding.cgPopularKeywords.addView(chip)
        }

        featuredCategories.forEach { category ->
            val chip = com.google.android.material.chip.Chip(requireContext()).apply {
                text = category
                isCheckable = false
                setOnClickListener {
                    binding.searchView.setQuery(category, true)
                }
            }
            binding.cgFeaturedCategories.addView(chip)
        }
    }

    private fun setupRecyclerView() {
        val onItemClick: (Story) -> Unit = { story ->
            val intent = Intent(requireContext(), BookDetailActivity::class.java).apply {
                putExtra("BOOK_ID", story.id)
                putExtra("BOOK_TITLE", story.title)
                putExtra("BOOK_AUTHOR", story.author)
                putExtra("BOOK_COVER", story.coverUrl)
                putExtra("BOOK_DESC", story.description)
                putExtra("BOOK_READ_URL", story.readUrl)
                putExtra("BOOK_SOURCE", story.source)
                putExtra("BOOK_PAGE_TITLE", story.pageTitle)
                putExtra("BOOK_DOWNLOAD_COUNT", story.downloadCount)
            }
            startActivity(intent)
        }

        bookAdapter = BookAdapter(onItemClick = onItemClick)
        discoveryAdapter = BookAdapter(onItemClick = onItemClick)

        val gridLayoutManager = GridLayoutManager(requireContext(), 2)
        gridLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (bookAdapter.getItemViewType(position) == BookAdapter.TYPE_LOADING) 2 else 1
            }
        }
        
        binding.rvResults.layoutManager = gridLayoutManager
        binding.rvResults.adapter = bookAdapter

        val discoveryLayoutManager = GridLayoutManager(requireContext(), 2)
        discoveryLayoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return if (discoveryAdapter.getItemViewType(position) == BookAdapter.TYPE_LOADING) 2 else 1
            }
        }
        binding.rvDiscovery.layoutManager = discoveryLayoutManager
        binding.rvDiscovery.adapter = discoveryAdapter

        binding.rvResults.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)
                if (dy > 0) { // Đang cuộn xuống
                    val visibleItemCount = gridLayoutManager.childCount
                    val totalItemCount = gridLayoutManager.itemCount
                    val firstVisibleItemPosition = gridLayoutManager.findFirstVisibleItemPosition()

                    if ((visibleItemCount + firstVisibleItemPosition) >= totalItemCount - 2
                        && firstVisibleItemPosition >= 0) {
                        viewModel.loadMore()
                    }
                }
            }
        })
    }

    private fun setupSearch() {
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                if (!query.isNullOrBlank()) {
                    viewModel.search(query, binding.cgSources.checkedChipId)
                } else {
                    Toast.makeText(requireContext(), getString(R.string.search_hint), Toast.LENGTH_SHORT).show()
                }
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                if (newText.isNullOrBlank()) {
                    binding.rvResults.visibility = View.GONE
                    binding.tvResultsTitle.visibility = View.GONE
                    binding.nsvSuggestions.visibility = View.VISIBLE
                    viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)
                }
                return false
            }
        })

        binding.cgSources.setOnCheckedStateChangeListener { _, _ ->
            val query = binding.searchView.query.toString()
            if (query.isNotBlank()) {
                viewModel.search(query, binding.cgSources.checkedChipId)
            } else {
                viewModel.loadDiscoverySuggestions(binding.cgSources.checkedChipId)
            }
        }
    }

    private fun observeViewModel() {
        viewModel.discoveryResults.observe(viewLifecycleOwner) { state ->
            if (binding.searchView.query.isNullOrBlank()) {
                when (state) {
                    is UiState.Loading -> {
                        showLoading(true)
                        binding.nsvSuggestions.visibility = View.GONE
                    }
                    is UiState.Success -> {
                        showLoading(false)
                        binding.nsvSuggestions.visibility = View.VISIBLE
                        discoveryAdapter.submitList(state.data)
                    }
                    is UiState.Error -> {
                        showLoading(false)
                        showError(state.message)
                    }
                    is UiState.Empty -> {
                        showLoading(false)
                        binding.nsvSuggestions.visibility = View.VISIBLE
                        discoveryAdapter.submitList(emptyList())
                        binding.tvDiscoveryTitle.visibility = View.GONE
                    }
                }
            }
        }

        viewModel.searchResults.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> {
                    showLoading(true)
                    binding.tvResultsTitle.visibility = View.GONE
                    binding.nsvSuggestions.visibility = View.GONE
                    binding.rvResults.visibility = View.GONE
                }
                is UiState.Success -> {
                    showLoading(false)
                    binding.nsvSuggestions.visibility = View.GONE
                    binding.rvResults.visibility = View.VISIBLE
                    bookAdapter.submitList(state.data.toList())
                    binding.tvResultsTitle.visibility = if (state.data.isNotEmpty()) View.VISIBLE else View.GONE
                }
                is UiState.Error -> {
                    showLoading(false)
                    showError(state.message)
                    binding.nsvSuggestions.visibility = View.GONE
                }
                is UiState.Empty -> {
                    showLoading(false)
                    showEmpty()
                    binding.nsvSuggestions.visibility = View.GONE
                }
            }
        }
    }

    private fun showLoading(isLoading: Boolean) {
        binding.layoutLoading.root.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.layoutError.root.visibility = View.GONE
        binding.layoutEmpty.root.visibility = View.GONE
    }

    private fun showError(msg: String) {
        binding.layoutLoading.root.visibility = View.GONE
        binding.layoutError.root.visibility = View.VISIBLE
        binding.layoutEmpty.root.visibility = View.GONE
    }

    private fun showEmpty() {
        binding.layoutLoading.root.visibility = View.GONE
        binding.layoutError.root.visibility = View.GONE
        binding.layoutEmpty.root.visibility = View.VISIBLE
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
