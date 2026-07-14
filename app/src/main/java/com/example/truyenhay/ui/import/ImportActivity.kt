package com.example.truyenhay.ui.import

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.truyenhay.R
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.repository.ImportRepository
import com.example.truyenhay.databinding.ActivityImportBinding
import com.example.truyenhay.databinding.ItemImportedFileBinding
import com.example.truyenhay.ui.reader.PdfReaderActivity
import com.example.truyenhay.ui.reader.ReaderActivity
import kotlinx.coroutines.launch

class ImportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityImportBinding
    private lateinit var repository: ImportRepository
    private val importedList = mutableListOf<Story>()
    private lateinit var adapter: ImportedFileAdapter

    private val selectFileLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                importFile(uri)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityImportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()

        repository = ImportRepository(this)

        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        setupRecyclerView()
        loadImportedFiles()

        binding.btnSelectFile.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                    "text/plain",
                    "text/html",
                    "application/xhtml+xml",
                    "application/epub+zip",
                    "application/pdf"
                ))
            }
            selectFileLauncher.launch(intent)
        }
    }

    private fun applyWindowInsets() {
        val toolbar = binding.toolbar

        val initialPaddingLeft = toolbar.paddingLeft
        val initialPaddingTop = toolbar.paddingTop
        val initialPaddingRight = toolbar.paddingRight
        val initialPaddingBottom = toolbar.paddingBottom

        val initialHeight = toolbar.layoutParams.height

        ViewCompat.setOnApplyWindowInsetsListener(toolbar) { view, insets ->
            val systemBars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )

            view.setPadding(
                initialPaddingLeft,
                initialPaddingTop + systemBars.top,
                initialPaddingRight,
                initialPaddingBottom
            )

            if (initialHeight > 0) {
                view.layoutParams = view.layoutParams.apply {
                    height = initialHeight + systemBars.top
                }
            }

            insets
        }

        // Xử lý insets dưới cho recycler view
        val rvInitialPaddingBottom = binding.rvImportedFiles.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rvImportedFiles) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                rvInitialPaddingBottom + systemBars.bottom
            )
            insets
        }
    }

    private fun setupRecyclerView() {
        adapter = ImportedFileAdapter(importedList, 
            onItemClick = { openReader(it) },
            onDeleteClick = { deleteFile(it) }
        )
        binding.rvImportedFiles.layoutManager = LinearLayoutManager(this)
        binding.rvImportedFiles.adapter = adapter
    }

    private fun loadImportedFiles() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            binding.importProgress.visibility = View.VISIBLE
            val files = repository.getImportedStories(uid)
            importedList.clear()
            importedList.addAll(files)
            adapter.notifyDataSetChanged()
            binding.importProgress.visibility = View.GONE
            updateEmptyState()
        }
    }

    private fun importFile(uri: Uri) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            binding.importProgress.visibility = View.VISIBLE
            val result = repository.importFile(uri, uid)
            binding.importProgress.visibility = View.GONE
            
            result.onSuccess { story ->
                loadImportedFiles()
                Toast.makeText(this@ImportActivity, getString(R.string.msg_imported_success, story.title), Toast.LENGTH_SHORT).show()
                openReader(story)
            }.onFailure { e ->
                Toast.makeText(this@ImportActivity, e.message ?: getString(R.string.state_error), Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun deleteFile(story: Story) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            repository.deleteImportedStory(story.id, uid)
            loadImportedFiles()
        }
    }

    private fun openReader(story: Story) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            repository.updateLastOpenedAt(story.id, uid)
            if (story.source == StorySource.LOCAL_PDF) {
                val intent = Intent(this@ImportActivity, PdfReaderActivity::class.java).apply {
                    putExtra("BOOK_TITLE", story.title)
                    putExtra("FILE_PATH", story.localFilePath)
                }
                startActivity(intent)
            } else {
                val intent = Intent(this@ImportActivity, ReaderActivity::class.java).apply {
                    putExtra("BOOK_ID", story.id)
                    putExtra("BOOK_TITLE", story.title)
                    putExtra("BOOK_SOURCE", story.source)
                    // Nội dung sẽ được ReaderActivity tải từ LOCAL_IMPORT
                }
                startActivity(intent)
            }
        }
    }

    private fun updateEmptyState() {
        binding.tvEmptyState.visibility = if (importedList.isEmpty()) View.VISIBLE else View.GONE
    }

    inner class ImportedFileAdapter(
        private val list: List<Story>,
        private val onItemClick: (Story) -> Unit,
        private val onDeleteClick: (Story) -> Unit
    ) : RecyclerView.Adapter<ImportedFileAdapter.ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemImportedFileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(list[position])
        }

        override fun getItemCount(): Int = list.size

        inner class ViewHolder(private val binding: ItemImportedFileBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(story: Story) {
                binding.tvFileTitle.text = story.title
                val ext = story.pageTitle?.substringAfterLast('.', "")?.uppercase() ?: "FILE"
                binding.tvFileInfo.text = "$ext • ${story.author}"
                
                binding.ivFileIcon.setImageResource(if (story.source == StorySource.LOCAL_PDF) R.drawable.ic_receipt_long else R.drawable.ic_menu_book)
                
                binding.root.setOnClickListener { onItemClick(story) }
                binding.btnDeleteFile.setOnClickListener { onDeleteClick(story) }
            }
        }
    }
}
