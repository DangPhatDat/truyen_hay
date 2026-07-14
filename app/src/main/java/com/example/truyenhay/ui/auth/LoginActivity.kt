package com.example.truyenhay.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.truyenhay.MainActivity
import com.example.truyenhay.R
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.databinding.ActivityLoginBinding
import com.example.truyenhay.util.NetworkUtils
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val authRepository = AuthRepository()

    private val googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken ?: throw Exception("Không có ID Token")
            signInWithFirebase(idToken)
        } catch (e: Exception) {
            Toast.makeText(this, "Đăng nhập Google thất bại: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Kiểm tra xem người dùng đã đăng nhập chưa.
        val currentUser = authRepository.getCurrentUser()
        if (currentUser != null && currentUser.isEmailVerified) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Kiểm tra nếu được chuyển hướng từ màn hình (Splash) hoặc Đăng ký với yêu cầu xác minh
        if (intent.getBooleanExtra("NEEDS_VERIFICATION", false)) {
            showVerificationDialog()
        }

        checkConnectivity()

        binding.btnLogin.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (validateInputs(email, password)) {
                signInWithEmail(email, password)
            }
        }

        binding.tvGoToRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.btnGoogleLogin.setOnClickListener {
            startGoogleSignIn()
        }

        binding.tvForgotPassword.setOnClickListener {
            showForgotPasswordDialog()
        }
    }

    private fun checkConnectivity() {
        if (!NetworkUtils.isInternetAvailable(this)) {
            binding.btnLogin.isEnabled = false
            binding.btnGoogleLogin.isEnabled = false
            Toast.makeText(this, getString(R.string.auth_error_login_failed) + ". " + getString(R.string.error_no_internet), Toast.LENGTH_LONG).show()
        }
    }

    private fun validateInputs(email: String, password: String): Boolean {
        if (email.isEmpty()) {
            binding.tilEmail.error = getString(R.string.auth_error_invalid_email)
            return false
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = getString(R.string.auth_error_invalid_email)
            return false
        }
        binding.tilEmail.error = null

        if (password.isEmpty()) {
            binding.tilPassword.error = getString(R.string.auth_error_password_length)
            return false
        }
        binding.tilPassword.error = null
        return true
    }

    private fun startGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        val googleSignInClient = GoogleSignIn.getClient(this, gso)
        googleSignInLauncher.launch(googleSignInClient.signInIntent)
    }

    private fun signInWithFirebase(idToken: String) {
        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.signInWithGoogle(idToken)
            setLoading(false)
            result.onSuccess {
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            }.onFailure { e ->
                Toast.makeText(this@LoginActivity, getString(R.string.auth_error_login_failed) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun signInWithEmail(email: String, password: String) {
        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.signInWithEmail(email, password)
            setLoading(false)
            result.onSuccess { user ->
                if (user.isEmailVerified) {
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } else {
                    showVerificationDialog()
                }
            }.onFailure { e ->
                Toast.makeText(this@LoginActivity, getLoginErrorMessage(e), Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun getLoginErrorMessage(exception: Throwable?): String {
        return when (exception) {
            is FirebaseAuthInvalidCredentialsException -> {
                when (exception.errorCode) {
                    "ERROR_WRONG_PASSWORD" -> "Sai mật khẩu"
                    "ERROR_INVALID_CREDENTIAL" -> "Sai mật khẩu"
                    "ERROR_INVALID_EMAIL" -> "Email không đúng định dạng"
                    else -> getString(R.string.auth_error_login_failed)
                }
            }
            is FirebaseAuthInvalidUserException -> "Tài khoản không tồn tại"
            else -> getString(R.string.auth_error_login_failed) + ": ${exception?.message}"
        }
    }

    private fun showVerificationDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.auth_email_verification_title))
            .setMessage(getString(R.string.auth_email_verification_msg))
            .setPositiveButton(getString(R.string.auth_email_verification_done)) { _, _ ->
                checkVerificationStatus()
            }
            .setNeutralButton(getString(R.string.auth_email_verification_resend)) { _, _ ->
                resendVerification()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun checkVerificationStatus() {
        lifecycleScope.launch {
            try {
                authRepository.reloadCurrentUser()
                val user = authRepository.getCurrentUser()
                if (user?.isEmailVerified == true) {
                    authRepository.createProfileIfNeeded(user)
                    startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                    finish()
                } else {
                    Toast.makeText(this@LoginActivity, getString(R.string.auth_email_verification_msg), Toast.LENGTH_SHORT).show()
                    showVerificationDialog()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LoginActivity, getString(R.string.state_error) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun resendVerification() {
        lifecycleScope.launch {
            val result = authRepository.sendEmailVerification()
            result.onSuccess {
                Toast.makeText(this@LoginActivity, getString(R.string.auth_email_verification_resend), Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(this@LoginActivity, getString(R.string.state_error) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showForgotPasswordDialog() {
        val email = binding.etEmail.text.toString().trim()
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, getString(R.string.auth_error_invalid_email), Toast.LENGTH_SHORT).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.auth_forgot_password_title))
            .setMessage(getString(R.string.auth_forgot_password_msg, email))
            .setPositiveButton(getString(R.string.action_save)) { _, _ ->
                lifecycleScope.launch {
                    val result = authRepository.sendPasswordResetEmail(email)
                    result.onSuccess {
                        Toast.makeText(this@LoginActivity, getString(R.string.auth_password_reset_sent), Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        Toast.makeText(this@LoginActivity, getString(R.string.state_error) + ": ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled = !isLoading
        binding.btnGoogleLogin.isEnabled = !isLoading
    }
}
