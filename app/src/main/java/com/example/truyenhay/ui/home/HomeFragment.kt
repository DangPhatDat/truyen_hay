package com.example.truyenhay.ui.home

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.FragmentHomeBinding
import com.example.truyenhay.ui.adapter.BookAdapter
import com.example.truyenhay.ui.adapter.ContinueReadingAdapter
import com.example.truyenhay.ui.base.UiState
import com.example.truyenhay.ui.detail.BookDetailActivity

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var continueReadingAdapter: ContinueReadingAdapter
    
    private val viewModel: HomeViewModel by viewModels {
        HomeViewModelFactory(StoryRepository(requireContext()))
    }

    private val bannerHandler = Handler(Looper.getMainLooper())
    private val bannerRunnable = object : Runnable {
        override fun run() {
            if (_binding != null) {
                val currentItem = binding.bannerViewpager.currentItem
                val totalItems = binding.bannerViewpager.adapter?.itemCount ?: 0
                if (totalItems > 0) {
                    binding.bannerViewpager.currentItem = (currentItem + 1) % totalItems
                }
                bannerHandler.postDelayed(this, 5000)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupRecyclerViews()
        setupBanner()
        observeViewModel()
        
        viewModel.fetchHomeStories()
        viewModel.fetchVietnameseSuggestions()
        
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        viewModel.fetchRecentHistory(uid)

        binding.layoutError.root.findViewById<View>(com.example.truyenhay.R.id.btn_retry).setOnClickListener {
            viewModel.fetchHomeStories()
            viewModel.fetchVietnameseSuggestions()
        }
    }


    private fun setupRecyclerViews() {
        continueReadingAdapter = ContinueReadingAdapter { story ->
            val intent = Intent(requireContext(), com.example.truyenhay.ui.reader.ReaderActivity::class.java).apply {
                putExtra("BOOK_ID", story.id)
                putExtra("BOOK_TITLE", story.title)
                putExtra("BOOK_AUTHOR", story.author)
                putExtra("BOOK_COVER", story.coverUrl)
                putExtra("BOOK_DESC", story.description)
                putExtra("BOOK_READ_URL", story.readUrl)
                putExtra("BOOK_SOURCE", story.source)
                putExtra("BOOK_PAGE_TITLE", story.pageTitle)
                putExtra("BOOK_SCROLL_Y", story.scrollY)
                putExtra("BOOK_DOWNLOAD_COUNT", story.downloadCount)
            }
            startActivity(intent)
        }
        binding.rvContinueReading.adapter = continueReadingAdapter

        binding.recentlyUpdatedRecyclerview.layoutManager = 
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        binding.trendingRecyclerview.layoutManager = LinearLayoutManager(requireContext())
        binding.vietnameseSuggestionsRecyclerview.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
    }

    private fun setupBanner() {
        binding.bannerViewpager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                val state = viewModel.homeStories.value
                if (state is UiState.Success) {
                    val story = state.data[position % state.data.size]
                    binding.bannerTitle.text = story.title
                    binding.bannerSubtitle.text = story.author
                }
            }
        })
    }

    private fun observeViewModel() {
        viewModel.homeStories.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Loading -> showLoading(true)
                is UiState.Success -> {
                    showLoading(false)
                    setupMainStories(state.data)
                }
                is UiState.Error -> showError(state.message)
                is UiState.Empty -> showEmpty()
            }
        }

        viewModel.vietnameseSuggestions.observe(viewLifecycleOwner) { state ->
            if (state is UiState.Success) {
                val adapter = createAdapter(state.data)
                binding.vietnameseSuggestionsRecyclerview.adapter = adapter
                binding.tvVietnameseTitle.visibility = View.VISIBLE
                binding.vietnameseSuggestionsRecyclerview.visibility = View.VISIBLE
            } else if (state is UiState.Empty || state is UiState.Error) {
                binding.tvVietnameseTitle.visibility = View.GONE
                binding.vietnameseSuggestionsRecyclerview.visibility = View.GONE
            }
        }

        viewModel.recentHistory.observe(viewLifecycleOwner) { history ->
            if (history.isNotEmpty()) {
                continueReadingAdapter.submitList(history)
                binding.llContinueReading.visibility = View.VISIBLE
            } else {
                binding.llContinueReading.visibility = View.GONE
            }
        }
    }

    private fun setupMainStories(stories: List<Story>) {
        val horizontalAdapter = createAdapter(stories, BookAdapter.STYLE_HORIZONTAL)
        val trendingAdapter = createAdapter(stories, BookAdapter.STYLE_TRENDING)
        
        binding.recentlyUpdatedRecyclerview.adapter = horizontalAdapter
        binding.trendingRecyclerview.adapter = trendingAdapter
        
        // Thiết lập Banner ViewPager
        val bannerStories = stories.take(5)
        binding.bannerViewpager.adapter = BannerAdapter(bannerStories) { story ->
            openDetail(story)
        }
        
        if (stories.isNotEmpty()) {
            val firstStory = stories[0]
            binding.bannerTitle.text = firstStory.title
            binding.bannerSubtitle.text = firstStory.author
        }
    }

    private fun createAdapter(stories: List<Story>, style: Int = BookAdapter.STYLE_GRID): BookAdapter {
        val adapter = BookAdapter(style) { story ->
            openDetail(story)
        }
        adapter.submitList(stories)
        return adapter
    }

    private fun openDetail(story: Story) {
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

    override fun onStart() {
        super.onStart()
        bannerHandler.postDelayed(bannerRunnable, 5000)
    }

    override fun onStop() {
        super.onStop()
        bannerHandler.removeCallbacks(bannerRunnable)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class BannerAdapter(
        private val stories: List<Story>,
        private val onClick: (Story) -> Unit
    ) : RecyclerView.Adapter<BannerAdapter.ViewHolder>() {
        
        inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivBanner: android.widget.ImageView = itemView.findViewById(R.id.iv_banner)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_banner, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val story = stories[position]
            Glide.with(holder.itemView)
                .load(story.coverUrl)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(holder.ivBanner)
            
            holder.itemView.setOnClickListener { onClick(story) }
        }

        override fun getItemCount() = stories.size
    }
}
