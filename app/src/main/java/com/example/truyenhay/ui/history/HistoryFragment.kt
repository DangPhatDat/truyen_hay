package com.example.truyenhay.ui.history

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.FragmentHistoryBinding
import com.example.truyenhay.ui.adapter.HistoryAdapter
import com.example.truyenhay.ui.reader.ReaderActivity
import kotlinx.coroutines.launch

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!
    private lateinit var repository: StoryRepository
    private lateinit var adapter: HistoryAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        repository = StoryRepository(requireContext())
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        loadHistory()
        
        // Nếu có nút xóa trong layout, hãy kết nối nó tại đây
    }

    private fun setupRecyclerView() {
        binding.rvHistory.layoutManager = LinearLayoutManager(requireContext())
        adapter = HistoryAdapter(emptyList()) { story ->
            val intent = Intent(requireContext(), ReaderActivity::class.java).apply {
                putExtra("BOOK_ID", story.id)
                putExtra("BOOK_TITLE", story.title)
                putExtra("BOOK_AUTHOR", story.author)
                putExtra("BOOK_COVER", story.coverUrl)
                putExtra("BOOK_DESC", story.description)
                putExtra("BOOK_READ_URL", story.readUrl)
                putExtra("BOOK_SOURCE", story.source)
                putExtra("BOOK_PAGE_TITLE", story.pageTitle)
            }
            startActivity(intent)
        }
        binding.rvHistory.adapter = adapter
    }

    private fun loadHistory() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            adapter.updateData(emptyList())
            binding.rvHistory.visibility = View.GONE
            binding.tvEmptyHistory.visibility = View.VISIBLE
            binding.tvEmptyHistory.text = "Vui lòng đăng nhập để xem lịch sử"
            return
        }

        lifecycleScope.launch {
            val history = repository.getReadingHistory(uid)
            activity?.runOnUiThread {
                if (history.isNotEmpty()) {
                    adapter.updateData(history)
                    binding.rvHistory.visibility = View.VISIBLE
                    binding.tvEmptyHistory.visibility = View.GONE
                } else {
                    binding.rvHistory.visibility = View.GONE
                    binding.tvEmptyHistory.visibility = View.VISIBLE
                    binding.tvEmptyHistory.text = "Chưa có lịch sử đọc"
                }
            }
        }
    }

    private fun clearHistory() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            repository.clearReadingHistory(uid)
            loadHistory()
        }
    }

    override fun onResume() {
        super.onResume()
        loadHistory()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
