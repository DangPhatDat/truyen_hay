package com.example.truyenhay.ui.settings

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.example.truyenhay.data.local.ReaderPreferences
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.ActivitySettingsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var repository: StoryRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var readerPrefs: ReaderPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.settingsAppBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        repository = StoryRepository(this)
        authRepository = AuthRepository()
        readerPrefs = ReaderPreferences(this)

        binding.settingsToolbar.setNavigationOnClickListener { finish() }

        setupClickListeners()
        updateStorageInfo()
        updateCacheInfo()
    }

    private fun setupClickListeners() {
        binding.btnClearHistory.setOnClickListener {
            showConfirmationDialog(
                getString(R.string.settings_clear_history),
                getString(R.string.settings_confirm_delete_msg)
            ) {
                lifecycleScope.launch {
                    val userId = authRepository.getCurrentUser()?.uid ?: ""
                    repository.clearReadingHistory(userId)
                    Toast.makeText(this@SettingsActivity, getString(R.string.settings_clear_history), Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnClearDownloads.setOnClickListener {
            showConfirmationDialog(
                getString(R.string.settings_clear_downloads),
                getString(R.string.settings_confirm_delete_msg)
            ) {
                lifecycleScope.launch {
                    val userId = authRepository.getCurrentUser()?.uid ?: ""
                    repository.clearAllDownloads(userId)
                    updateStorageInfo()
                    Toast.makeText(this@SettingsActivity, getString(R.string.settings_clear_downloads), Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.btnClearCache.setOnClickListener {
            lifecycleScope.launch {
                clearCache()
                updateCacheInfo()
                Toast.makeText(this@SettingsActivity, getString(R.string.settings_clear_cache), Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnResetReader.setOnClickListener {
            readerPrefs.resetToDefault()
            Toast.makeText(this, getString(R.string.settings_reset_reader), Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStorageInfo() {
        lifecycleScope.launch {
            val userId = authRepository.getCurrentUser()?.uid ?: ""
            val count = repository.getDownloadedStoriesCount(userId)
            val bytes = repository.getOfflineStorageSize(userId)
            val sizeMb = bytes / (1024.0 * 1024.0)
            
            val info = if (count > 0) {
                String.format(Locale.getDefault(), "%d truyện • %.2f MB", count, sizeMb)
            } else {
                getString(R.string.bookshelf_empty_downloads)
            }
            binding.tvDownloadInfo.text = info
        }
    }

    private fun updateCacheInfo() {
        lifecycleScope.launch {
            val bytes = getCacheSize()
            val sizeMb = bytes / (1024.0 * 1024.0)
            binding.tvCacheInfo.text = getString(R.string.settings_clear_cache_desc)
        }
    }

    private suspend fun getCacheSize(): Long = withContext(Dispatchers.IO) {
        var size: Long = 0
        size += getDirSize(applicationContext.cacheDir)
        size += getDirSize(applicationContext.externalCacheDir)
        size
    }

    private fun getDirSize(dir: File?): Long {
        var size: Long = 0
        if (dir != null && dir.isDirectory) {
            val children = dir.listFiles()
            if (children != null) {
                for (child in children) {
                    size += if (child.isDirectory) getDirSize(child) else child.length()
                }
            }
        } else if (dir != null && dir.isFile) {
            size += dir.length()
        }
        return size
    }

    private suspend fun clearCache() = withContext(Dispatchers.IO) {
        Glide.get(applicationContext).clearDiskCache()
        try {
            deleteDir(applicationContext.cacheDir)
            deleteDir(applicationContext.externalCacheDir)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun deleteDir(dir: File?): Boolean {
        if (dir != null && dir.isDirectory) {
            val children = dir.list()
            if (children != null) {
                for (i in children.indices) {
                    val success = deleteDir(File(dir, children[i]))
                    if (!success) return false
                }
            }
            return dir.delete()
        } else if (dir != null && dir.isFile) {
            return dir.delete()
        }
        return false
    }

    private fun showConfirmationDialog(title: String, message: String, onConfirm: () -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(R.string.settings_action_delete) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.settings_action_cancel, null)
            .show()
    }
}
