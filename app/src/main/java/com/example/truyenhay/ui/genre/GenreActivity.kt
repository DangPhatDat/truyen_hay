package com.example.truyenhay.ui.genre

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.ActivityGenreBinding
import com.example.truyenhay.ui.adapter.BookAdapter
import com.example.truyenhay.ui.detail.BookDetailActivity

class GenreActivity : AppCompatActivity() {

    private lateinit var binding: ActivityGenreBinding
    private lateinit var repository: StoryRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGenreBinding.inflate(layoutInflater)
        setContentView(binding.root)
        repository = StoryRepository(this)

        val genreName = intent.getStringExtra("GENRE_NAME")
        binding.genreToolbar.title = genreName
        binding.genreToolbar.setNavigationOnClickListener { finish() }

        setupRecyclerView(genreName)
    }

    private fun setupRecyclerView(genreName: String?) {
        binding.rvGenreBooks.layoutManager = GridLayoutManager(this, 3)
        val adapter = BookAdapter { story ->
            val intent = Intent(this, BookDetailActivity::class.java).apply {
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
        binding.rvGenreBooks.adapter = adapter

        // Sử dụng tìm kiếm làm phương thức thay thế cho thể loại/chủ đề trong repository
        repository.searchGutendexStories(genreName ?: "") { result ->
            runOnUiThread {
                result.onSuccess { stories ->
                    adapter.updateData(stories)
                }
            }
        }
    }
}
