package com.example.truyenhay.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.View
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
import com.example.truyenhay.data.model.Story
import com.example.truyenhay.data.model.StorySource
import com.example.truyenhay.data.model.Comment
import com.example.truyenhay.data.model.Rating
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.data.repository.CommentRepository
import com.example.truyenhay.data.repository.RatingRepository
import com.example.truyenhay.data.repository.StoryRepository
import com.example.truyenhay.databinding.ActivityBookDetailBinding
import com.example.truyenhay.util.NetworkUtils
import com.example.truyenhay.ui.adapter.CommentAdapter
import com.example.truyenhay.ui.adapter.RatingAdapter
import com.example.truyenhay.ui.reader.ReaderActivity
import com.example.truyenhay.ui.vip.VipActivity
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import android.util.Log

class BookDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookDetailBinding
    private lateinit var repository: StoryRepository
    private val authRepository = AuthRepository()
    private val commentRepository = CommentRepository()
    private val ratingRepository = RatingRepository()
    private lateinit var commentAdapter: CommentAdapter
    private lateinit var ratingAdapter: RatingAdapter
    private var currentStory: Story? = null
    private var myRating: Rating? = null
    private var isFavorite = false
    private var isDownloaded = false
    private var isMetadataOnly = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityBookDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            // Áp dụng đệm dưới nếu có các chế độ xem căn lề dưới
            insets
        }
        
        repository = StoryRepository(this)

        val rawId = intent.getStringExtra("BOOK_ID") ?: ""
        val source = intent.getSerializableExtra("BOOK_SOURCE") as? StorySource ?: StorySource.GUTENDEX
        val pageTitle = intent.getStringExtra("BOOK_PAGE_TITLE")
        
        // Chuẩn hóa ID để đảm bảo tính nhất quán
        val id = when {
            rawId.startsWith("gutendex_") || rawId.startsWith("wikisource_") || rawId.length > 20 -> rawId
            source == StorySource.GUTENDEX -> "gutendex_$rawId"
            source == StorySource.WIKISOURCE_VI -> "wikisource_$pageTitle"
            else -> rawId
        }

        val title = intent.getStringExtra("BOOK_TITLE") ?: "N/A"
        val author = intent.getStringExtra("BOOK_AUTHOR") ?: "Không rõ tác giả"
        val coverUrl = intent.getStringExtra("BOOK_COVER")
        val description = intent.getStringExtra("BOOK_DESC") ?: "Chưa có mô tả"
        val readUrl = intent.getStringExtra("BOOK_READ_URL")
        val downloadCount = intent.getIntExtra("BOOK_DOWNLOAD_COUNT", 0)

        currentStory = Story(
            id = id,
            title = title,
            author = author,
            coverUrl = coverUrl,
            description = description,
            readUrl = readUrl,
            source = source,
            pageTitle = pageTitle,
            downloadCount = downloadCount
        )

        binding.detailTitle.text = title
        binding.detailAuthor.text = author
        binding.detailSummary.text = description

        Log.d("Comments", "Đã mở Chi tiết sách. RawId: $rawId, NormalizedId: $id")

        // Cập nhật giao diện số lượt tải
        if (source == StorySource.GUTENDEX && downloadCount > 0) {
            binding.tvDownloadCount.visibility = View.VISIBLE
            binding.tvDownloadCount.text = getString(R.string.detail_download_count, currentStory?.formatCount(downloadCount.toLong()))
        } else if (source == StorySource.WIKISOURCE_VI && !pageTitle.isNullOrBlank()) {
            lifecycleScope.launch {
                val views = repository.getWikisourcePageviews(pageTitle)
                if (views > 0) {
                    binding.tvDownloadCount.visibility = View.VISIBLE
                    binding.tvDownloadCount.setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_visibility, 0, 0, 0)
                    binding.tvDownloadCount.text = getString(R.string.detail_views, currentStory?.formatCount(views))
                } else {
                    binding.tvDownloadCount.visibility = View.VISIBLE
                    binding.tvDownloadCount.text = "Wikisource VI"
                }
            }
        } else {
            binding.tvDownloadCount.visibility = View.GONE
        }

        // Cập nhật thống kê nếu đang hiển thị
        // Lưu ý: activity_book_detail.xml hiện đang ẩn một số view theo yêu cầu trước đó.
        
        Glide.with(this)
            .load(coverUrl)
            .placeholder(android.R.drawable.ic_menu_report_image)
            .into(binding.storyDetailCover)

        binding.btnReadNow.setOnClickListener {
            val intent = Intent(this, ReaderActivity::class.java).apply {
                putExtra("BOOK_ID", id)
                putExtra("BOOK_TITLE", title)
                putExtra("BOOK_AUTHOR", author)
                putExtra("BOOK_COVER", coverUrl)
                putExtra("BOOK_DESC", description)
                putExtra("BOOK_READ_URL", readUrl)
                putExtra("BOOK_SOURCE", source)
                putExtra("BOOK_PAGE_TITLE", pageTitle)
            }
            startActivity(intent)
        }
        
        val canRead = when(source) {
            StorySource.GUTENDEX -> !readUrl.isNullOrBlank()
            StorySource.WIKISOURCE_VI -> !pageTitle.isNullOrBlank()
            StorySource.LOCAL_IMPORT, StorySource.LOCAL_PDF -> true
        }

        if (!canRead) {
            binding.btnReadNow.isEnabled = false
            binding.btnReadNow.text = getString(R.string.state_error)
        }

        binding.toolbar.setNavigationOnClickListener { finish() }
        
        checkOfflineMode()
        checkFavoriteStatus(id)
        checkDownloadStatus(id)
        setupKeyboardHandling()
        
        binding.btnBookmark.setOnClickListener {
            toggleFavorite()
        }

        binding.btnDownload.setOnClickListener {
            if (isDownloaded) {
                removeDownload()
            } else if (isMetadataOnly) {
                if (!NetworkUtils.isInternetAvailable(this)) {
                    Toast.makeText(this, getString(R.string.bookshelf_need_internet_msg), Toast.LENGTH_SHORT).show()
                } else {
                    checkVipAndDownload()
                }
            } else {
                checkVipAndDownload()
            }
        }

        setupComments(id)
        setupRatings(id)

        if (intent.getBooleanExtra("OPEN_READER", false) && canRead) {
            binding.btnReadNow.performClick()
        }
    }

    private fun checkOfflineMode() {
        if (!NetworkUtils.isInternetAvailable(this)) {
            binding.etComment.isEnabled = false
            binding.etComment.hint = getString(R.string.error_no_internet)
            binding.btnSendComment.isEnabled = false
            
            binding.etReview.isEnabled = false
            binding.etReview.hint = getString(R.string.error_no_internet)
            binding.btnSubmitRating.isEnabled = false
            binding.ratingBarInput.isEnabled = false

            if (!isDownloaded) {
                binding.btnDownload.isEnabled = false
                binding.btnDownload.alpha = 0.5f
            }
        }
    }

    private fun setupComments(storyId: String) {
        commentAdapter = CommentAdapter { comment ->
            showDeleteCommentDialog(comment)
        }
        binding.rvComments.adapter = commentAdapter

        lifecycleScope.launch {
            commentRepository.getComments(storyId)
                .catch { e ->
                    Log.e("BookDetailActivity", "Lỗi khi tải bình luận", e)
                    binding.tvEmptyComments.visibility = View.VISIBLE
                    binding.tvEmptyComments.text = getString(R.string.error_no_internet)
                }
                .collectLatest { comments ->
                    Log.d("Comments", "Đã tải số lượng bình luận cho $storyId = ${comments.size}")
                    commentAdapter.submitList(comments)
                    binding.tvEmptyComments.text = getString(R.string.detail_no_comments)
                    binding.tvEmptyComments.visibility = if (comments.isEmpty()) View.VISIBLE else View.GONE
                }
        }

        binding.btnSendComment.setOnClickListener {
            val content = binding.etComment.text.toString()
            if (content.isNotBlank()) {
                postComment(storyId, content)
            }
        }
    }

    private fun showDeleteCommentDialog(comment: Comment) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.detail_delete_comment_title))
            .setMessage(getString(R.string.detail_delete_comment_msg))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ ->
                lifecycleScope.launch {
                    val result = commentRepository.deleteComment(comment.id)
                    if (result.isFailure) {
                        Toast.makeText(this@BookDetailActivity, getString(R.string.state_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun postComment(storyId: String, content: String) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            Toast.makeText(this, getString(R.string.msg_please_login), Toast.LENGTH_SHORT).show()
            return
        }

        Log.d("Comments", "Đang đăng bình luận cho storyId: $storyId")

        lifecycleScope.launch {
            val profile = authRepository.getUserProfile(user.uid)
            val comment = Comment(
                storyId = storyId,
                userId = user.uid,
                userName = profile?.displayName ?: user.displayName ?: "User",
                userAvatar = profile?.avatarUrl ?: user.photoUrl?.toString(),
                content = content
            )
            val result = commentRepository.postComment(comment)
            if (result.isSuccess) {
                binding.etComment.text?.clear()
                Log.d("Comments", "Đã đăng bình luận thành công tới $storyId")
            } else {
                Toast.makeText(this@BookDetailActivity, getString(R.string.state_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupRatings(storyId: String) {
        ratingAdapter = RatingAdapter()
        binding.rvRatings.adapter = ratingAdapter

        val currentUser = FirebaseAuth.getInstance().currentUser

        lifecycleScope.launch {
            Log.d("Ratings", "storyId hiện tại = $storyId")
            ratingRepository.listenRatings(storyId)
                .catch { e ->
                    Log.e("BookDetailActivity", "Lỗi khi tải đánh giá", e)
                }
                .collectLatest { ratings ->
                    Log.d("Ratings", "Đã tải số lượng đánh giá = ${ratings.size}")
                    // Sắp xếp tại client để tránh lỗi yêu cầu index của Firestore
                    val sortedRatings = ratings.sortedByDescending { it.createdAt?.seconds ?: 0L }
                    
                    val summary = ratingRepository.calculateSummary(sortedRatings)
                    binding.tvRatingAvg.text = String.format(java.util.Locale.US, "%.1f", summary.average)
                    binding.ratingBarAvg.rating = summary.average
                    binding.tvRatingCount.text = "${summary.count} đánh giá"

                    // Hiển thị tất cả đánh giá
                    ratingAdapter.submitList(sortedRatings)
                    binding.tvEmptyRatings.visibility = if (sortedRatings.isEmpty()) View.VISIBLE else View.GONE
                    Log.d("Ratings", "Số lượng đánh giá hiển thị = ${sortedRatings.size}")
                }
        }

        if (currentUser != null) {
            lifecycleScope.launch {
                myRating = ratingRepository.getMyRating(storyId, currentUser.uid)
                updateMyRatingUI()
            }
        }

        binding.btnSubmitRating.setOnClickListener {
            if (currentUser == null) {
                Toast.makeText(this, getString(R.string.msg_please_login), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            submitRating(storyId, currentUser)
        }

        binding.btnDeleteRating.setOnClickListener {
            myRating?.let { rating ->
                showDeleteRatingDialog(rating.id)
            }
        }
    }

    private fun updateMyRatingUI() {
        myRating?.let { rating ->
            binding.ratingBarInput.rating = rating.ratingValue.toFloat()
            binding.etReview.setText(rating.reviewText)
            binding.btnSubmitRating.text = getString(R.string.action_save)
            
            if (rating.createdAt != null && ratingRepository.canDeleteRating(rating.createdAt)) {
                binding.btnDeleteRating.visibility = View.VISIBLE
            } else {
                binding.btnDeleteRating.visibility = View.GONE
                if (rating.createdAt != null) {
                    binding.tvYourRatingLabel.text = getString(R.string.detail_your_rating_limited)
                }
            }
        }
    }

    private fun submitRating(storyId: String, user: com.google.firebase.auth.FirebaseUser) {
        val ratingValue = binding.ratingBarInput.rating.toInt()
        if (ratingValue < 1) {
            Toast.makeText(this, getString(R.string.state_error), Toast.LENGTH_SHORT).show()
            return
        }
        val reviewText = binding.etReview.text.toString()

        lifecycleScope.launch {
            val profile = authRepository.getUserProfile(user.uid)
            val rating = Rating(
                storyId = storyId,
                userId = user.uid,
                userName = profile?.displayName ?: user.displayName ?: "User",
                userAvatar = profile?.avatarUrl ?: user.photoUrl?.toString(),
                ratingValue = ratingValue,
                reviewText = reviewText
            )
            val result = ratingRepository.submitOrUpdateRating(rating)
            if (result.isSuccess) {
                Toast.makeText(this@BookDetailActivity, getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                // Tải lại đánh giá của tôi để cập nhật UI chính xác
                myRating = ratingRepository.getMyRating(storyId, user.uid)
                updateMyRatingUI()
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: getString(R.string.state_error)
                Toast.makeText(this@BookDetailActivity, getString(R.string.state_error) + ": $errorMsg", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showDeleteRatingDialog(ratingId: String) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.detail_delete_rating_title))
            .setMessage(getString(R.string.detail_delete_rating_msg))
            .setPositiveButton(getString(R.string.action_delete)) { _, _ ->
                lifecycleScope.launch {
                    val result = ratingRepository.deleteRating(ratingId)
                    result.onSuccess {
                        Toast.makeText(this@BookDetailActivity, getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                        myRating = null
                        binding.ratingBarInput.rating = 0f
                        binding.etReview.text?.clear()
                        binding.btnSubmitRating.text = getString(R.string.detail_submit_rating)
                        binding.btnDeleteRating.visibility = View.GONE
                        binding.tvYourRatingLabel.text = getString(R.string.detail_your_rating)
                    }.onFailure { e ->
                        Toast.makeText(this@BookDetailActivity, e.message ?: getString(R.string.state_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun checkDownloadStatus(storyId: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            val entity = repository.getDownloadedStoryById(storyId, uid)
            isDownloaded = entity?.isLocalAvailable == true
            isMetadataOnly = entity != null && !entity.isLocalAvailable
            updateDownloadUI()
        }
    }

    private fun checkVipAndDownload() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            val profile = authRepository.getUserProfile(uid)
            if (profile?.isVipActive() == true) {
                startDownload(uid)
            } else {
                showVipRequiredDialog()
            }
        }
    }

    private fun showVipRequiredDialog() {
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(getString(R.string.detail_vip_required_title))
            .setMessage(getString(R.string.detail_vip_required_msg))
            .setPositiveButton(getString(R.string.title_vip)) { _, _ ->
                startActivity(Intent(this, VipActivity::class.java))
            }
            .setNegativeButton(getString(R.string.action_later), null)
            .show()
    }

    private fun startDownload(userId: String) {
        val story = currentStory ?: return
        binding.btnDownload.visibility = View.GONE
        binding.downloadProgress.visibility = View.VISIBLE
        
        lifecycleScope.launch {
            val result = repository.downloadStory(story, userId)
            binding.downloadProgress.visibility = View.GONE
            binding.btnDownload.visibility = View.VISIBLE
            
            result.onSuccess {
                isDownloaded = true
                updateDownloadUI()
                Toast.makeText(this@BookDetailActivity, getString(R.string.detail_downloaded), Toast.LENGTH_SHORT).show()
            }.onFailure { t ->
                Toast.makeText(this@BookDetailActivity, getString(R.string.state_error) + ": ${t.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun removeDownload() {
        val story = currentStory ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.detail_remove_download_title))
            .setMessage(getString(R.string.detail_remove_download_msg))
            .setPositiveButton(getString(R.string.detail_remove_local)) { _, _ ->
                lifecycleScope.launch {
                    repository.removeDownloadedStory(story.id, uid, false)
                    isDownloaded = false
                    updateDownloadUI()
                    Toast.makeText(this@BookDetailActivity, getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(getString(R.string.detail_remove_account)) { _, _ ->
                lifecycleScope.launch {
                    repository.removeDownloadedStory(story.id, uid, true)
                    isDownloaded = false
                    updateDownloadUI()
                    Toast.makeText(this@BookDetailActivity, getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun updateDownloadUI() {
        if (isDownloaded) {
            binding.btnDownload.text = getString(R.string.detail_downloaded)
            binding.btnDownload.setIconResource(R.drawable.ic_cloud_upload)
        } else if (isMetadataOnly) {
            binding.btnDownload.text = getString(R.string.bookshelf_download_now)
            binding.btnDownload.setIconResource(R.drawable.ic_download)
        } else {
            binding.btnDownload.text = getString(R.string.detail_download_offline)
            binding.btnDownload.setIconResource(R.drawable.ic_download)
        }
    }

    private fun checkFavoriteStatus(storyId: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        lifecycleScope.launch {
            isFavorite = repository.isFavorite(storyId, uid)
            updateFavoriteUI()
        }
    }

    private fun setupKeyboardHandling() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime())
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            
            binding.nestedScrollView.updatePadding(bottom = imeInsets.bottom + systemBars.bottom)
            insets
        }

        binding.etComment.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.nestedScrollView.postDelayed({
                    binding.nestedScrollView.smoothScrollTo(0, binding.layoutCommentInput.top)
                }, 300)
            }
        }
        
        binding.etReview.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.nestedScrollView.postDelayed({
                    binding.nestedScrollView.smoothScrollTo(0, binding.etReview.top)
                }, 300)
            }
        }
    }

    private fun toggleFavorite() {
        val story = currentStory ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid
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
