package com.example.truyenhay.ui.bookshelf

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.repository.ImportRepository
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.data.repository.CloudBookshelfRepository
import com.example.truyenhay.databinding.FragmentBookshelfBinding
import com.example.truyenhay.ui.adapter.BookAdapter
import com.example.truyenhay.R
import com.example.truyenhay.ui.detail.BookDetailActivity
import com.example.truyenhay.ui.reader.PdfReaderActivity
import com.example.truyenhay.ui.reader.ReaderActivity
import com.example.truyenhay.util.NetworkUtils
import com.google.android.material.tabs.TabLayout
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import java.io.File

class BookshelfFragment : Fragment() {

    private var _binding: FragmentBookshelfBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: StoryRepository
    private lateinit var importRepository: ImportRepository
    private lateinit var cloudRepository: CloudBookshelfRepository
    private lateinit var adapter: BookAdapter
    private var favoriteJob: Job? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookshelfBinding.inflate(inflater, container, false)
        repository = StoryRepository(requireContext())
        importRepository = ImportRepository(requireContext())
        cloudRepository = CloudBookshelfRepository(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupTabs()
        checkOfflineState()
        loadFavorites()
        syncCloudData()
    }

    private fun checkOfflineState() {
        if (!NetworkUtils.isInternetAvailable(requireContext())) {
            binding.tvOfflineSync.visibility = View.VISIBLE
        } else {
            binding.tvOfflineSync.visibility = View.GONE
        }
    }

    private fun syncCloudData() {
        if (!NetworkUtils.isInternetAvailable(requireContext())) return
        
        lifecycleScope.launch {
            binding.pbSync.visibility = View.VISIBLE
            cloudRepository.syncBookmarksFromCloud()
            cloudRepository.syncDownloadsFromCloud()
            binding.pbSync.visibility = View.GONE
            
            // Tải lại tab hiện tại sau khi đồng bộ
            activity?.runOnUiThread {
                onResume()
            }
        }
    }

    private fun setupTabs() {
        binding.tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab?) {
                favoriteJob?.cancel() // Hủy luồng (flow) đang diễn ra khi chuyển tab
                when (tab?.position) {
                    0 -> loadFavorites()
                    1 -> loadDownloads()
                    2 -> loadImportedFiles()
                }
            }
            override fun onTabUnselected(tab: TabLayout.Tab?) {}
            override fun onTabReselected(tab: TabLayout.Tab?) {}
        })
    }

    private fun setupRecyclerView() {
        binding.rvBookshelf.layoutManager = GridLayoutManager(requireContext(), 3)
        adapter = BookAdapter { story ->
            if (!story.isLocalAvailable) {
                showDownloadConfirmDialog(story)
                return@BookAdapter
            }

            if (story.source == StorySource.LOCAL_PDF) {
                val intent = Intent(requireContext(), PdfReaderActivity::class.java).apply {
                    putExtra("BOOK_TITLE", story.title)
                    putExtra("FILE_PATH", story.localFilePath)
                }
                startActivity(intent)
            } else if (story.source == StorySource.LOCAL_IMPORT) {
                val intent = Intent(requireContext(), ReaderActivity::class.java).apply {
                    putExtra("BOOK_ID", story.id)
                    putExtra("BOOK_TITLE", story.title)
                    putExtra("BOOK_SOURCE", story.source)
                    putExtra("LOCAL_CONTENT", story.localContent)
                }
                startActivity(intent)
            } else {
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
        }
        binding.rvBookshelf.adapter = adapter
    }

    private fun showDownloadConfirmDialog(story: Story) {
        if (!NetworkUtils.isInternetAvailable(requireContext())) {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.bookshelf_need_internet_title))
                .setMessage(getString(R.string.bookshelf_need_internet_msg))
                .setPositiveButton(getString(R.string.auth_email_verification_done), null)
                .show()
            return
        }
        
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.bookshelf_download_confirm_title))
            .setMessage(getString(R.string.bookshelf_download_confirm_msg))
            .setPositiveButton(getString(R.string.action_download)) { _, _ ->
                downloadRemoteItem(story)
            }
            .setNegativeButton(getString(R.string.action_later), null)
            .show()
    }

    private fun downloadRemoteItem(story: Story) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        
        lifecycleScope.launch {
            binding.pbSync.visibility = View.VISIBLE
            
            // Tải lại từ nguồn gốc bằng logic hiện có trong StoryRepository
            val result = repository.downloadStory(story, uid)
            
            binding.pbSync.visibility = View.GONE
            if (result.isSuccess) {
                Toast.makeText(requireContext(), getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                // Làm mới tab hiện tại
                onResume()
            } else {
                val error = result.exceptionOrNull()?.message ?: getString(R.string.state_error)
                Toast.makeText(requireContext(), getString(R.string.state_error) + ": $error", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadFavorites() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            adapter.updateData(emptyList())
            binding.rvBookshelf.visibility = View.GONE
            binding.tvEmptyState.text = getString(R.string.msg_please_login)
            binding.tvEmptyState.visibility = View.VISIBLE
            return
        }

        favoriteJob?.cancel()
        favoriteJob = viewLifecycleOwner.lifecycleScope.launch {
            repository.getFavoriteStoriesFlow(uid).collectLatest { favorites ->
                if (favorites.isNotEmpty()) {
                    adapter.updateData(favorites)
                    binding.rvBookshelf.visibility = View.VISIBLE
                    binding.tvEmptyState.visibility = View.GONE
                } else {
                    adapter.updateData(emptyList())
                    binding.rvBookshelf.visibility = View.GONE
                    binding.tvEmptyState.text = getString(R.string.bookshelf_empty_favorites)
                    binding.tvEmptyState.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun loadDownloads() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            val downloads = repository.getDownloadedStories(uid)
            activity?.runOnUiThread {
                if (downloads.isNotEmpty()) {
                    adapter.updateData(downloads)
                    binding.rvBookshelf.visibility = View.VISIBLE
                    binding.tvEmptyState.visibility = View.GONE
                } else {
                    binding.rvBookshelf.visibility = View.GONE
                    binding.tvEmptyState.text = getString(R.string.bookshelf_empty_downloads)
                    binding.tvEmptyState.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun loadImportedFiles() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            val imported = importRepository.getImportedStories(uid)
            activity?.runOnUiThread {
                if (imported.isNotEmpty()) {
                    adapter.updateData(imported)
                    binding.rvBookshelf.visibility = View.VISIBLE
                    binding.tvEmptyState.visibility = View.GONE
                } else {
                    binding.rvBookshelf.visibility = View.GONE
                    binding.tvEmptyState.text = getString(R.string.bookshelf_empty_imported)
                    binding.tvEmptyState.visibility = View.VISIBLE
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        when (binding.tabLayout.selectedTabPosition) {
            0 -> loadFavorites()
            1 -> loadDownloads()
            2 -> loadImportedFiles()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
