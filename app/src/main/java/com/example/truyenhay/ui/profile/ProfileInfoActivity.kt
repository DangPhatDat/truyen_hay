package com.example.truyenhay.ui.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.databinding.ActivityProfileInfoBinding
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class ProfileInfoActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileInfoBinding
    private val authRepository = AuthRepository()
    private lateinit var imagePickerLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityProfileInfoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        binding.toolbar.setNavigationOnClickListener { finish() }

        // Initialize Image Picker
        imagePickerLauncher = registerForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri == null) {
                Toast.makeText(this, "Không chọn được ảnh", Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            Log.d("ProfileInfoActivity", "Selected avatar uri = $uri")
            handleSelectedAvatar(uri)
        }

        loadUserData()

        binding.fabEditAvatar.setOnClickListener {
            imagePickerLauncher.launch("image/*")
        }

        binding.btnSave.setOnClickListener {
            saveChanges()
        }
    }

    private fun loadUserData() {
        val user = authRepository.getCurrentUser() ?: return
        binding.etEmail.setText(user.email)
        
        lifecycleScope.launch {
            val profile = authRepository.getUserProfile(user.uid)
            if (profile != null) {
                // Fallback name logic
                val finalName = profile.displayName.ifEmpty { 
                    user.displayName?.ifEmpty { null } ?: user.email ?: getString(R.string.profile_name_new)
                }
                binding.etDisplayName.setText(finalName)
                binding.etBio.setText(profile.bio)

                displayProfileAvatar(profile)
            }
        }
    }

    private fun displayProfileAvatar(profile: com.example.truyenhay.data.model.UserProfile) {
        val user = FirebaseAuth.getInstance().currentUser
        if (!profile.avatarBase64.isNullOrEmpty()) {
            val bytes = android.util.Base64.decode(profile.avatarBase64, android.util.Base64.NO_WRAP)
            Glide.with(this)
                .load(bytes)
                .placeholder(R.drawable.ic_person)
                .circleCrop()
                .into(binding.ivAvatar)
        } else {
            val avatarUrl = profile.avatarUrl ?: user?.photoUrl?.toString()
            if (!avatarUrl.isNullOrBlank()) {
                Glide.with(this)
                    .load(avatarUrl)
                    .placeholder(R.drawable.ic_person)
                    .circleCrop()
                    .into(binding.ivAvatar)
            } else {
                binding.ivAvatar.setImageResource(R.drawable.ic_person)
            }
        }
    }

    private fun handleSelectedAvatar(uri: Uri) {
        lifecycleScope.launch {
            try {
                showLoading(true)

                val base64 = withContext(Dispatchers.IO) {
                    uriToCompressedBase64(uri)
                }

                Log.d("ProfileInfoActivity", "Avatar base64 length = ${base64.length}")

                if (base64.length > 300_000) {
                    showLoading(false)
                    Toast.makeText(this@ProfileInfoActivity, "Ảnh quá lớn, vui lòng chọn ảnh khác", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val uid = FirebaseAuth.getInstance().currentUser?.uid
                if (uid == null) {
                    showLoading(false)
                    Toast.makeText(this@ProfileInfoActivity, "Vui lòng đăng nhập lại", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                val avatarResult = authRepository.updateAvatarBase64(
                    uid = uid,
                    avatarBase64 = base64,
                    avatarMimeType = "image/jpeg",
                    context = this@ProfileInfoActivity
                )

                if (avatarResult.isFailure) {
                    throw avatarResult.exceptionOrNull()
                        ?: Exception("Không thể lưu ảnh đại diện")
                }

                // Update UI instantly
                val bytes = Base64.decode(base64, Base64.NO_WRAP)
                Glide.with(this@ProfileInfoActivity)
                    .load(bytes)
                    .placeholder(R.drawable.ic_person)
                    .circleCrop()
                    .into(binding.ivAvatar)

                Log.d("ProfileInfoActivity", "Avatar saved to Firestore")

                Toast.makeText(this@ProfileInfoActivity, "Cập nhật ảnh đại diện thành công", Toast.LENGTH_SHORT).show()
                showLoading(false)
            } catch (e: Exception) {
                showLoading(false)
                Log.e("ProfileInfoActivity", "Update avatar failed", e)
                Toast.makeText(this@ProfileInfoActivity, "Không thể cập nhật ảnh đại diện", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun saveChanges() {
        val user = authRepository.getCurrentUser() ?: return
        val newName = binding.etDisplayName.text.toString()
        val newBio = binding.etBio.text.toString()

        if (newName.isBlank()) {
            Toast.makeText(this, getString(R.string.label_display_name) + " " + getString(R.string.state_empty).lowercase(), Toast.LENGTH_SHORT).show()
            return
        }

        binding.btnSave.isEnabled = false
        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                // Update text info
                val textResult = authRepository.updateUserProfile(user.uid, newName, newBio, this@ProfileInfoActivity)
                if (textResult.isFailure) {
                    throw textResult.exceptionOrNull() ?: Exception("Không thể cập nhật thông tin")
                }
                
                Toast.makeText(this@ProfileInfoActivity, getString(R.string.msg_update_success), Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(this@ProfileInfoActivity, getString(R.string.state_error) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                binding.btnSave.isEnabled = true
                binding.progressBar.visibility = View.GONE
            }
        }
    }

    private fun uriToCompressedBase64(uri: Uri): String {
        val inputStream = contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open selected image")

        val originalBitmap = BitmapFactory.decodeStream(inputStream)
            ?: throw IllegalArgumentException("Cannot decode selected image")

        inputStream.close()

        val resizedBitmap = resizeBitmap(originalBitmap, 256)

        val outputStream = ByteArrayOutputStream()
        resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 50, outputStream)

        val bytes = outputStream.toByteArray()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun resizeBitmap(bitmap: Bitmap, maxSize: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height

        val scale = maxSize.toFloat() / maxOf(width, height).toFloat()
        val newWidth = (width * scale).toInt()
        val newHeight = (height * scale).toInt()

        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun showLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnSave.isEnabled = !isLoading
        binding.fabEditAvatar.isEnabled = !isLoading
    }
}
