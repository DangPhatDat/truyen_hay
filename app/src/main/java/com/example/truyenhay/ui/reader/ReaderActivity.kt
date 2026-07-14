package com.example.truyenhay.ui.reader

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.truyenhay.R
import com.example.truyenhay.data.local.ReaderPreferences
import com.example.truyenhay.data.local.StyleEngine
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.ActivityReaderBinding
import com.example.truyenhay.databinding.BottomSheetReaderSettingsBinding
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch

class ReaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReaderBinding
    private lateinit var repository: StoryRepository
    private lateinit var prefs: ReaderPreferences
    private var rawContent: String? = null
    private var currentStory: Story? = null
    private var isFavorite = false
    private var savedScrollY = 0
    private var bookId: String = ""
    private var currentPageTitle: String? = null
    private var autoScrollHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var autoScrollRunnable: Runnable? = null
    private var isSettingsOpen = false
    private var isUiVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(binding.readerAppBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            // Áp dụng đệm dưới cho WebView hoặc container nếu cần
            binding.bookWebview.updatePadding(bottom = systemBars.bottom)
            insets
        }
        
        repository = StoryRepository(this)
        prefs = ReaderPreferences(this)

        bookId = intent.getStringExtra("BOOK_ID") ?: ""
        val title = intent.getStringExtra("BOOK_TITLE") ?: "N/A"
        val author = intent.getStringExtra("BOOK_AUTHOR") ?: "Không rõ tác giả"
        val coverUrl = intent.getStringExtra("BOOK_COVER")
        val description = intent.getStringExtra("BOOK_DESC") ?: ""
        val readUrl = intent.getStringExtra("BOOK_READ_URL")
        val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra("BOOK_SOURCE", StorySource::class.java) ?: StorySource.GUTENDEX
        } else {
            @Suppress("DEPRECATION")
            (intent.getSerializableExtra("BOOK_SOURCE") as? StorySource) ?: StorySource.GUTENDEX
        }
        currentPageTitle = intent.getStringExtra("BOOK_PAGE_TITLE")
        savedScrollY = intent.getIntExtra("BOOK_SCROLL_Y", 0)

        currentStory = Story(bookId, title, author, coverUrl, description, readUrl, source, currentPageTitle, scrollY = savedScrollY)

        binding.tvToolbarTitle.text = title
        binding.readerToolbar.setNavigationOnClickListener { finish() }
        
        binding.btnReaderSettings.setOnClickListener { showSettings() }
        binding.btnBookmark.setOnClickListener { toggleFavorite() }

        setupWebView()
        setupAutoScroll()
        // setupNavigation() // Đã loại bỏ
        checkFavoriteStatus(bookId)
        loadSavedPosition()
        
        if (source == StorySource.LOCAL_IMPORT) {
            val localContent = intent.getStringExtra("LOCAL_CONTENT")
            if (localContent != null) {
                rawContent = localContent
                applySettings()
            } else {
                checkOfflineContent(bookId, source, readUrl, currentPageTitle, title, author, coverUrl, description)
            }
        } else {
            checkOfflineContent(bookId, source, readUrl, currentPageTitle, title, author, coverUrl, description)
        }
    }

    /* Đã loại bỏ các nút điều hướng
    private fun setupNavigation() {
        binding.btnPrevChapter.setOnClickListener { navigateToNeighbor("prev") }
        binding.btnNextChapter.setOnClickListener { navigateToNeighbor("next") }
    }
    */

    private fun navigateToNeighbor(direction: String) {
        val content = rawContent ?: return
        // Regex đơn giản để tìm các liên kết dạng "Tiếp", "Sau", "Next" hoặc "Trước", "Lùi", "Previous"
        val regex = if (direction == "next") {
            """<a\s+[^>]*?title="([^"]+)"[^>]*?>[^<]*?(?:Tiếp|Sau|Next)[^<]*?</a>""".toRegex(RegexOption.IGNORE_CASE)
        } else {
            """<a\s+[^>]*?title="([^"]+)"[^>]*?>[^<]*?(?:Trước|Lùi|Previous)[^<]*?</a>""".toRegex(RegexOption.IGNORE_CASE)
        }

        val match = regex.find(content)
        if (match != null) {
            val targetTitle = match.groups[1]?.value
            if (targetTitle != null) {
                savedScrollY = 0 // Đặt lại vị trí cuộn cho trang mới
                loadWikisourceContent(targetTitle)
            }
        } else {
            Toast.makeText(this, getString(R.string.state_error), Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkOfflineContent(
        id: String, source: StorySource, readUrl: String?, pageTitle: String?,
        title: String, author: String, coverUrl: String?, description: String
    ) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        lifecycleScope.launch {
            val localContent = if (uid.isNotEmpty()) repository.getOfflineContent(id, uid) else null
            if (localContent != null) {
                rawContent = localContent
                applySettings()
                Toast.makeText(this@ReaderActivity, R.string.reader_offline_mode, Toast.LENGTH_SHORT).show()
            } else {
                loadOnlineContent(source, readUrl, pageTitle)
            }
            if (uid.isNotEmpty()) {
                saveToHistory(id, title, author, coverUrl, description, readUrl, source, pageTitle, uid)
            }
        }
    }

    private fun loadOnlineContent(
        source: StorySource, readUrl: String?, pageTitle: String?
    ) {
        when (source) {
            StorySource.GUTENDEX -> {
                if (!readUrl.isNullOrBlank()) {
                    loadGutendexContent(readUrl)
                } else {
                    showError(getString(R.string.reader_error_invalid_url))
                }
            }
            StorySource.WIKISOURCE_VI -> {
                if (!pageTitle.isNullOrBlank()) {
                    loadWikisourceContent(pageTitle)
                } else {
                    showError(getString(R.string.reader_error_invalid_page))
                }
            }
            StorySource.LOCAL_IMPORT -> {
                val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
                if (uid.isEmpty()) {
                    showError(getString(R.string.msg_please_login))
                    return
                }
                // Đã được xử lý hoặc sẽ được tải từ DB nếu thiếu
                lifecycleScope.launch {
                    val story = repository.getImportedStoryById(bookId, uid)
                    if (story != null && story.localContent != null) {
                        rawContent = story.localContent
                        applySettings()
                    } else {
                        showError(getString(R.string.state_error))
                    }
                }
            }
            else -> {}
        }
    }

    private fun setupWebView() {
        binding.bookWebview.settings.apply {
            javaScriptEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
        }
        
        // Thêm đệm cho WebView để nội dung không bị che khuất sau toolbar lúc đầu
        binding.bookWebview.post {
            applyWebViewPadding()
        }
        
        val gestureDetector = android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
                toggleUiVisibility()
                return true
            }
        })

        binding.bookWebview.setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    stopAutoScroll()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    if (prefs.autoScrollEnabled && !isSettingsOpen) {
                        startAutoScroll()
                    }
                }
            }
            v.performClick()
            false
        }
        binding.bookWebview.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                binding.readerProgress.visibility = View.GONE
                restoreScrollPosition()
                if (prefs.autoScrollEnabled && !isSettingsOpen) {
                    startAutoScroll()
                }
            }
        }
    }

    private fun setupAutoScroll() {
        autoScrollRunnable = object : Runnable {
            override fun run() {
                if (prefs.autoScrollEnabled && !isSettingsOpen) {
                    val scrollAmount = prefs.autoScrollSpeed / 5
                    if (scrollAmount > 0) {
                        binding.bookWebview.scrollBy(0, scrollAmount)
                    } else {
                        // Tốc độ cực chậm: cuộn 1px mỗi 60ms
                        if (System.currentTimeMillis() % 60 < 30) {
                            binding.bookWebview.scrollBy(0, 1)
                        }
                    }
                    autoScrollHandler.postDelayed(this, 30)
                }
            }
        }
    }

    private fun startAutoScroll() {
        if (!prefs.autoScrollEnabled) return
        autoScrollRunnable?.let {
            autoScrollHandler.removeCallbacks(it)
            autoScrollHandler.postDelayed(it, 1000) // Bắt đầu sau một khoảng trễ ngắn
        }
    }

    private fun stopAutoScroll() {
        autoScrollRunnable?.let {
            autoScrollHandler.removeCallbacks(it)
        }
    }

    private fun loadSavedPosition() {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            val history = repository.getReadingHistoryById(bookId, uid)
            savedScrollY = history?.scrollY ?: 0
        }
    }

    private fun restoreScrollPosition() {
        if (savedScrollY > 0) {
            val restoreAction = object : Runnable {
                var attempts = 0
                override fun run() {
                    if (binding.bookWebview.contentHeight > 0 || attempts > 5) {
                        binding.bookWebview.scrollTo(0, savedScrollY)
                    } else {
                        attempts++
                        binding.bookWebview.postDelayed(this, 200)
                    }
                }
            }
            binding.bookWebview.post(restoreAction)
        }
    }

    override fun onPause() {
        super.onPause()
        stopAutoScroll()
        saveScrollPosition()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.autoScrollEnabled && !isSettingsOpen) {
            startAutoScroll()
        }
    }

    private fun saveScrollPosition() {
        val currentScrollY = binding.bookWebview.scrollY
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (bookId.isNotEmpty()) {
            lifecycleScope.launch {
                repository.updateReadingPosition(bookId, uid, currentScrollY)
            }
        }
    }

    private fun loadGutendexContent(url: String) {
        binding.readerProgress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val result = repository.fetchUrlContent(url)
            result.onSuccess { content ->
                rawContent = content
                applySettings()
            }.onFailure {
                binding.readerProgress.visibility = View.GONE
                showError(getString(R.string.reader_error_no_network))
            }
        }
    }

    private fun loadWikisourceContent(pageTitle: String) {
        currentPageTitle = pageTitle
        binding.readerProgress.visibility = View.VISIBLE
        repository.getWikisourceHtml(pageTitle) { result ->
            runOnUiThread {
                result.onSuccess { html ->
                    rawContent = html
                    applySettings()
                    // binding.readerNavigation.visibility = View.VISIBLE // Đã loại bỏ
                }.onFailure { t ->
                    showError(getString(R.string.state_error) + ": ${t.message}")
                }
            }
        }
    }

    private fun applyWebViewPadding() {
        val appBarHeight = binding.readerAppBar.height
        val systemBars = ViewCompat.getRootWindowInsets(binding.root)
            ?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        val navHeight = systemBars?.bottom ?: 0
        
        // Chèn đệm qua JS vào phần body của nội dung webview
        val js = "javascript:(function() { " +
                "document.body.style.paddingTop = '${appBarHeight}px'; " +
                "document.body.style.paddingBottom = '${navHeight}px'; " +
                "})()"
        binding.bookWebview.evaluateJavascript(js, null)
    }

    private fun toggleUiVisibility() {
        isUiVisible = !isUiVisible
        if (isUiVisible) {
            showUi()
        } else {
            hideUi()
        }
    }

    private fun showUi() {
        isUiVisible = true
        binding.readerAppBar.animate().translationY(0f).setDuration(300).start()

        
        // Điều chỉnh đệm WebView để văn bản không bị che dưới giao diện
        val appBarHeight = binding.readerAppBar.height
        val navHeight = 0 // if (binding.readerNavigation.visibility == View.VISIBLE) binding.readerNavigation.height else 0
        val js = "javascript:(function() { " +
                "document.body.style.paddingTop = '${appBarHeight}px'; " +
                "document.body.style.paddingBottom = '${navHeight}px'; " +
                "})()"
        binding.bookWebview.evaluateJavascript(js, null)

        // Hiển thị thanh trạng thái
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.show(android.view.WindowInsets.Type.statusBars())
        } else {
            @Suppress("DEPRECATION")
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    private fun hideUi() {
        isUiVisible = false
        binding.readerAppBar.animate().translationY(-binding.readerAppBar.height.toFloat()).setDuration(300).start()


        val js = "javascript:(function() { " +
                "document.body.style.paddingTop = '${prefs.margin}px'; " +
                "document.body.style.paddingBottom = '${prefs.margin}px'; " +
                "})()"
        binding.bookWebview.evaluateJavascript(js, null)

        // Ẩn thanh trạng thái
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.hide(android.view.WindowInsets.Type.statusBars())
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    private fun applySettings() {
        val content = rawContent ?: return
        
        // Màu mặc định cho khu vực thanh công cụ
        val defaultBgColor = androidx.core.content.ContextCompat.getColor(this, R.color.surface)
        val defaultTextColor = androidx.core.content.ContextCompat.getColor(this, R.color.text_primary)

        // Điều chỉnh header giao diện - Cố định theo màu mặc định
        binding.readerAppBar.setBackgroundColor(defaultBgColor)
        binding.readerToolbar.setBackgroundColor(defaultBgColor)
        binding.tvToolbarTitle.setTextColor(defaultTextColor)
        binding.readerToolbar.navigationIcon?.setTint(defaultTextColor)
        binding.btnReaderSettings.setColorFilter(defaultTextColor)
        binding.btnBookmark.setColorFilter(defaultTextColor)
        
        window.statusBarColor = defaultBgColor
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Kiểm tra xem bề mặt là sáng hay tối để thiết lập biểu tượng thanh trạng thái
            val isLight = true // bề mặt thường sáng ở chế độ Sáng/Ngày
            var flags = window.decorView.systemUiVisibility
            flags = if (isLight) flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR else flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
            window.decorView.systemUiVisibility = flags
        }

        // Áp dụng kiểu dáng cho WebView
        val bgColorString = StyleEngine.getBgColor(prefs)
        val textColorString = StyleEngine.getTextColor(prefs)
        val jsCall = "javascript:if(typeof updateStyles === 'function') { updateStyles(${prefs.fontSize}, ${prefs.lineSpacing}, ${prefs.margin}, '${prefs.fontFamily}', '${prefs.alignment}', '$bgColorString', '$textColorString'); }"
        
        // Nếu nội dung đã được tải, chỉ cập nhật kiểu dáng qua JS để bảo toàn vị trí cuộn
        if (binding.bookWebview.url != null && binding.bookWebview.url != "about:blank") {
            binding.bookWebview.evaluateJavascript(jsCall, null)
        } else {
            val styledHtml = StyleEngine.wrapHtml(content, prefs)
            binding.bookWebview.loadDataWithBaseURL(
                "https://vi.wikisource.org/",
                styledHtml,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    private fun showSettings() {
        isSettingsOpen = true
        stopAutoScroll()
        
        val dialog = BottomSheetDialog(this)
        val dialogBinding = BottomSheetReaderSettingsBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        // Khởi tạo trạng thái giao diện
        dialogBinding.tvFontSize.text = prefs.fontSize.toString()
        dialogBinding.tvScrollSpeed.text = prefs.autoScrollSpeed.toString()
        dialogBinding.switchAutoScroll.isChecked = prefs.autoScrollEnabled
        
        updateSelectionUI(dialogBinding)

        // Tự động cuộn
        dialogBinding.switchAutoScroll.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoScrollEnabled = isChecked
            if (!isChecked) stopAutoScroll()
        }

        dialogBinding.btnSpeedDecrease.setOnClickListener {
            if (prefs.autoScrollSpeed > 1) {
                prefs.autoScrollSpeed--
                dialogBinding.tvScrollSpeed.text = prefs.autoScrollSpeed.toString()
            }
        }

        dialogBinding.btnSpeedIncrease.setOnClickListener {
            if (prefs.autoScrollSpeed < 50) {
                prefs.autoScrollSpeed++
                dialogBinding.tvScrollSpeed.text = prefs.autoScrollSpeed.toString()
            }
        }

        // Chủ đề
        dialogBinding.themeLight.setOnClickListener { updateTheme(ReaderPreferences.THEME_LIGHT, dialogBinding) }
        dialogBinding.themeSepia.setOnClickListener { updateTheme(ReaderPreferences.THEME_SEPIA, dialogBinding) }
        dialogBinding.themeDark.setOnClickListener { updateTheme(ReaderPreferences.THEME_DARK, dialogBinding) }
        dialogBinding.themeCream.setOnClickListener { updateTheme(ReaderPreferences.THEME_CREAM, dialogBinding) }
        dialogBinding.themeGray.setOnClickListener { updateTheme(ReaderPreferences.THEME_GRAY, dialogBinding) }
        dialogBinding.themeGreen.setOnClickListener { updateTheme(ReaderPreferences.THEME_GREEN, dialogBinding) }

        // Giãn dòng
        val spacingViews = listOf(
            dialogBinding.spacing1 to ReaderPreferences.SPACING_1,
            dialogBinding.spacing2 to ReaderPreferences.SPACING_2,
            dialogBinding.spacing3 to ReaderPreferences.SPACING_3,
            dialogBinding.spacing4 to ReaderPreferences.SPACING_4,
            dialogBinding.spacing5 to ReaderPreferences.SPACING_5,
            dialogBinding.spacing6 to ReaderPreferences.SPACING_6,
            dialogBinding.spacing7 to ReaderPreferences.SPACING_7
        )
        spacingViews.forEach { (view, value) ->
            view.setOnClickListener {
                prefs.lineSpacing = value
                updateSelectionUI(dialogBinding)
                applySettings()
            }
        }

        // Lề
        val marginViews = listOf(
            dialogBinding.margin1 to ReaderPreferences.MARGIN_1,
            dialogBinding.margin2 to ReaderPreferences.MARGIN_2,
            dialogBinding.margin3 to ReaderPreferences.MARGIN_3,
            dialogBinding.margin4 to ReaderPreferences.MARGIN_4
        )
        marginViews.forEach { (view, value) ->
            view.setOnClickListener {
                prefs.margin = value
                updateSelectionUI(dialogBinding)
                applySettings()
            }
        }

        // Căn lề
        dialogBinding.btnAlignLeft.setOnClickListener {
            prefs.alignment = ReaderPreferences.ALIGN_LEFT
            updateSelectionUI(dialogBinding)
            applySettings()
        }
        dialogBinding.btnAlignJustify.setOnClickListener {
            prefs.alignment = ReaderPreferences.ALIGN_JUSTIFY
            updateSelectionUI(dialogBinding)
            applySettings()
        }

        // Cỡ chữ
        dialogBinding.btnFontDecrease.setOnClickListener {
            if (prefs.fontSize > 12) {
                prefs.fontSize -= 2
                dialogBinding.tvFontSize.text = prefs.fontSize.toString()
                applySettings()
            }
        }
        dialogBinding.btnFontIncrease.setOnClickListener {
            if (prefs.fontSize < 32) {
                prefs.fontSize += 2
                dialogBinding.tvFontSize.text = prefs.fontSize.toString()
                applySettings()
            }
        }

        // Phông chữ
        dialogBinding.btnFontDefault.setOnClickListener { updateFont(ReaderPreferences.FONT_DEFAULT, dialogBinding) }
        dialogBinding.btnFontSerif.setOnClickListener { updateFont(ReaderPreferences.FONT_SERIF, dialogBinding) }
        dialogBinding.btnFontCursive.setOnClickListener { updateFont(ReaderPreferences.FONT_CURSIVE, dialogBinding) }
        dialogBinding.btnFontMono.setOnClickListener { updateFont(ReaderPreferences.FONT_MONOSPACE, dialogBinding) }
        dialogBinding.btnFontRoboto.setOnClickListener { updateFont(ReaderPreferences.FONT_ROBOTO, dialogBinding) }
        dialogBinding.btnFontMerriweather.setOnClickListener { updateFont(ReaderPreferences.FONT_MERRIWEATHER, dialogBinding) }
        dialogBinding.btnFontPlayfair.setOnClickListener { updateFont(ReaderPreferences.FONT_PLAYFAIR, dialogBinding) }
        dialogBinding.btnFontLato.setOnClickListener { updateFont(ReaderPreferences.FONT_LATO, dialogBinding) }
        dialogBinding.btnFontOswald.setOnClickListener { updateFont(ReaderPreferences.FONT_OSWALD, dialogBinding) }
        dialogBinding.btnFontMontserrat.setOnClickListener { updateFont(ReaderPreferences.FONT_MONTSERRAT, dialogBinding) }
        dialogBinding.btnFontPtSerif.setOnClickListener { updateFont(ReaderPreferences.FONT_PT_SERIF, dialogBinding) }
        dialogBinding.btnFontSourceSans.setOnClickListener { updateFont(ReaderPreferences.FONT_SOURCE_SANS, dialogBinding) }
        dialogBinding.btnFontTimes.setOnClickListener { updateFont(ReaderPreferences.FONT_TIMES_NEW_ROMAN, dialogBinding) }
        dialogBinding.btnFontRaleway.setOnClickListener { updateFont(ReaderPreferences.FONT_RALEWAY, dialogBinding) }
        dialogBinding.btnFontOpenSans.setOnClickListener { updateFont(ReaderPreferences.FONT_OPEN_SANS, dialogBinding) }

        dialog.setOnDismissListener {
            isSettingsOpen = false
            if (prefs.autoScrollEnabled) startAutoScroll()
        }

        dialog.show()
    }

    private fun updateTheme(theme: String, binding: BottomSheetReaderSettingsBinding) {
        prefs.theme = theme
        updateSelectionUI(binding)
        applySettings()
    }

    private fun updateFont(font: String, binding: BottomSheetReaderSettingsBinding) {
        prefs.fontFamily = font
        updateSelectionUI(binding)
        applySettings()
    }

    private fun updateSelectionUI(binding: BottomSheetReaderSettingsBinding) {
        // Xóa tất cả các điểm nhấn chủ đề
        val themes = listOf(binding.themeLight, binding.themeSepia, binding.themeDark, binding.themeCream, binding.themeGray, binding.themeGreen)
        themes.forEach { it.background = null }
        when(prefs.theme) {
            ReaderPreferences.THEME_LIGHT -> binding.themeLight.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.THEME_SEPIA -> binding.themeSepia.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.THEME_DARK -> binding.themeDark.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.THEME_CREAM -> binding.themeCream.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.THEME_GRAY -> binding.themeGray.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.THEME_GREEN -> binding.themeGreen.setBackgroundResource(R.drawable.bg_reader_option_selected)
        }

        // Giãn dòng
        val spacingViews = listOf(binding.spacing1, binding.spacing2, binding.spacing3, binding.spacing4, binding.spacing5, binding.spacing6, binding.spacing7)
        spacingViews.forEach { it.setBackgroundResource(R.drawable.bg_reader_option_unselected) }
        when(prefs.lineSpacing) {
            ReaderPreferences.SPACING_1 -> binding.spacing1.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_2 -> binding.spacing2.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_3 -> binding.spacing3.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_4 -> binding.spacing4.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_5 -> binding.spacing5.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_6 -> binding.spacing6.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.SPACING_7 -> binding.spacing7.setBackgroundResource(R.drawable.bg_reader_option_selected)
        }

        // Lề
        val marginViews = listOf(binding.margin1, binding.margin2, binding.margin3, binding.margin4)
        marginViews.forEach { it.setBackgroundResource(R.drawable.bg_reader_option_unselected) }
        when(prefs.margin) {
            ReaderPreferences.MARGIN_1 -> binding.margin1.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.MARGIN_2 -> binding.margin2.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.MARGIN_3 -> binding.margin3.setBackgroundResource(R.drawable.bg_reader_option_selected)
            ReaderPreferences.MARGIN_4 -> binding.margin4.setBackgroundResource(R.drawable.bg_reader_option_selected)
        }

        // Căn lề
        binding.btnAlignLeft.setBackgroundResource(if (prefs.alignment == ReaderPreferences.ALIGN_LEFT) R.drawable.bg_reader_option_selected else R.drawable.bg_reader_option_unselected)
        binding.btnAlignJustify.setBackgroundResource(if (prefs.alignment == ReaderPreferences.ALIGN_JUSTIFY) R.drawable.bg_reader_option_selected else R.drawable.bg_reader_option_unselected)

        // Phông chữ
        val fontButtons = listOf(
            binding.btnFontDefault to ReaderPreferences.FONT_DEFAULT,
            binding.btnFontSerif to ReaderPreferences.FONT_SERIF,
            binding.btnFontCursive to ReaderPreferences.FONT_CURSIVE,
            binding.btnFontMono to ReaderPreferences.FONT_MONOSPACE,
            binding.btnFontRoboto to ReaderPreferences.FONT_ROBOTO,
            binding.btnFontMerriweather to ReaderPreferences.FONT_MERRIWEATHER,
            binding.btnFontPlayfair to ReaderPreferences.FONT_PLAYFAIR,
            binding.btnFontLato to ReaderPreferences.FONT_LATO,
            binding.btnFontOswald to ReaderPreferences.FONT_OSWALD,
            binding.btnFontMontserrat to ReaderPreferences.FONT_MONTSERRAT,
            binding.btnFontPtSerif to ReaderPreferences.FONT_PT_SERIF,
            binding.btnFontSourceSans to ReaderPreferences.FONT_SOURCE_SANS,
            binding.btnFontTimes to ReaderPreferences.FONT_TIMES_NEW_ROMAN,
            binding.btnFontRaleway to ReaderPreferences.FONT_RALEWAY,
            binding.btnFontOpenSans to ReaderPreferences.FONT_OPEN_SANS
        )
        fontButtons.forEach { (btn, font) ->
            btn.alpha = if (prefs.fontFamily == font) 1.0f else 0.5f
        }
    }

    private fun saveToHistory(
        id: String, title: String, author: String, coverUrl: String?, 
        description: String, readUrl: String?, source: StorySource, pageTitle: String?,
        userId: String
    ) {
        val story = Story(id, title, author, coverUrl, description, readUrl, source, pageTitle, scrollY = savedScrollY)
        lifecycleScope.launch {
            try {
                repository.saveReadingHistory(story, userId)
            } catch (e: Exception) {}
        }
    }

    private fun showError(message: String) {
        binding.readerProgress.visibility = View.GONE
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun checkFavoriteStatus(storyId: String) {
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            isFavorite = repository.isFavorite(storyId, uid)
            updateFavoriteUI()
        }
    }

    private fun toggleFavorite() {
        val story = currentStory ?: return
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, getString(R.string.msg_please_login), Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            if (isFavorite) {
                repository.removeFromFavorites(story.id, uid)
                isFavorite = false
            } else {
                repository.addToFavorites(story, uid)
                isFavorite = true
            }
            updateFavoriteUI()
        }
    }

    private fun updateFavoriteUI() {
        if (isFavorite) {
            binding.btnBookmark.setImageResource(R.drawable.ic_bookmark)
        } else {
            binding.btnBookmark.setImageResource(R.drawable.ic_bookmark_border)
        }
    }
}
