package com.example.truyenhay.ui.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.truyenhay.R
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.databinding.ActivityRegisterBinding
import com.example.truyenhay.util.NetworkUtils
import kotlinx.coroutines.launch

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val authRepository = AuthRepository()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        checkConnectivity()

        binding.btnRegister.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()
            val confirmPassword = binding.etConfirmPassword.text.toString().trim()

            if (validateInputs(name, email, password, confirmPassword)) {
                signUpWithEmail(email, password, name)
            }
        }

        binding.tvGoToLogin.setOnClickListener {
            finish()
        }
    }

    private fun checkConnectivity() {
        if (!NetworkUtils.isInternetAvailable(this)) {
            binding.btnRegister.isEnabled = false
            Toast.makeText(this, getString(R.string.auth_error_register_failed) + ". " + getString(R.string.error_no_internet), Toast.LENGTH_LONG).show()
        }
    }

    private fun validateInputs(name: String, email: String, password: String, confirm: String): Boolean {
        var isValid = true
        
        if (name.isEmpty()) {
            binding.tilName.error = getString(R.string.label_display_name) + " " + getString(R.string.state_empty).lowercase()
            isValid = false
        } else {
            binding.tilName.error = null
        }

        if (email.isEmpty()) {
            binding.tilEmail.error = getString(R.string.auth_error_invalid_email)
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = getString(R.string.auth_error_invalid_email)
            isValid = false
        } else {
            binding.tilEmail.error = null
        }

        if (password.length < 6) {
            binding.tilPassword.error = getString(R.string.auth_error_password_length)
            isValid = false
        } else {
            binding.tilPassword.error = null
        }

        if (confirm != password) {
            binding.tilConfirmPassword.error = getString(R.string.auth_error_password_mismatch)
            isValid = false
        } else {
            binding.tilConfirmPassword.error = null
        }

        return isValid
    }

    private fun signUpWithEmail(email: String, password: String, name: String) {
        setLoading(true)
        lifecycleScope.launch {
            val result = authRepository.signUpWithEmail(email, password, name)
            setLoading(false)
            result.onSuccess {
                Toast.makeText(this@RegisterActivity, getString(R.string.msg_update_success), Toast.LENGTH_LONG).show()
                val intent = Intent(this@RegisterActivity, LoginActivity::class.java)
                intent.putExtra("NEEDS_VERIFICATION", true)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
                startActivity(intent)
                finish()
            }.onFailure { e ->
                Toast.makeText(this@RegisterActivity, getString(R.string.auth_error_register_failed) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnRegister.isEnabled = !isLoading
    }
}
