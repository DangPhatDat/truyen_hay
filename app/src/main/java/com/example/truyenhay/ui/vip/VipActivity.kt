package com.example.truyenhay.ui.vip

import android.content.Context
import android.os.Bundle
import android.os.CountDownTimer
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.truyenhay.R
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.databinding.ActivityVipBinding
import com.example.truyenhay.util.NetworkUtils
import com.example.truyenhay.util.UserCache
import androidx.lifecycle.lifecycleScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.ListenerRegistration
import java.net.URLEncoder
import java.util.*

class VipActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVipBinding
    private val authRepository = AuthRepository()
    private val firestore = FirebaseFirestore.getInstance()
    private var paymentListener: ListenerRegistration? = null
    private var currentPaymentId: String? = null
    private var expiresAtMillis: Long = 0
    private var countDownTimer: CountDownTimer? = null

    companion object {
        const val BANK_NAME = "MB Bank"
        const val BANK_CODE = "MBBank"
        const val BANK_ACCOUNT_NUMBER = "0363593094"
        const val BANK_ACCOUNT_HOLDER = "LE DAI NGHIA"
        const val VIP_PRICE = 20000
        const val EXPIRATION_TIME = 15 * 60 * 1000L // 15 minutes

        private const val PREFS_NAME = "vip_payment_prefs"
        private const val KEY_PAYMENT_ID = "payment_id"
        private const val KEY_TRANSFER_CONTENT = "transfer_content"
        private const val KEY_EXPIRES_AT = "expires_at"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityVipBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = systemBars.top)
            insets
        }

        binding.toolbar.setNavigationOnClickListener { finish() }

        checkExistingPayment()
        checkConnectivity()

        binding.btnPay.setOnClickListener {
            createPaymentRequest()
        }

        binding.btnMarkedPaid.setOnClickListener {
            markAsPaid()
        }
    }

    private fun checkConnectivity() {
        if (!NetworkUtils.isInternetAvailable(this)) {
            binding.btnPay.isEnabled = false
            binding.btnPay.text = getString(R.string.error_no_internet)
            Toast.makeText(this, getString(R.string.error_no_internet), Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkExistingPayment() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val paymentId = prefs.getString(KEY_PAYMENT_ID, null)
        val content = prefs.getString(KEY_TRANSFER_CONTENT, null)
        val expiresAt = prefs.getLong(KEY_EXPIRES_AT, 0)

        if (paymentId != null && content != null && expiresAt > System.currentTimeMillis()) {
            currentPaymentId = paymentId
            expiresAtMillis = expiresAt
            showPaymentInstruction(content)
            listenToPaymentStatus(paymentId)
            startCountDown(expiresAt)
        } else if (paymentId != null) {
            clearPendingPayment()
            expirePaymentInFirestore(paymentId)
        }
    }

    private fun savePendingPayment(id: String, content: String, expiresAt: Long) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PAYMENT_ID, id)
            .putString(KEY_TRANSFER_CONTENT, content)
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .apply()
    }

    private fun clearPendingPayment() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        currentPaymentId = null
        expiresAtMillis = 0
        countDownTimer?.cancel()
    }

    private fun expirePaymentInFirestore(paymentId: String) {
        firestore.collection("vip_payments").document(paymentId)
            .update("status", "expired")
    }

    private fun startCountDown(expiresAt: Long) {
        countDownTimer?.cancel()
        val remaining = expiresAt - System.currentTimeMillis()
        if (remaining <= 0) {
            handlePaymentExpiration()
            return
        }

        countDownTimer = object : CountDownTimer(remaining, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val minutes = (millisUntilFinished / 1000) / 60
                val seconds = (millisUntilFinished / 1000) % 60
                binding.tvPaymentCountdown.text = String.format(Locale.getDefault(), "Thời gian còn lại: %02d:%02d", minutes, seconds)
            }

            override fun onFinish() {
                handlePaymentExpiration()
            }
        }.start()
    }

    private fun handlePaymentExpiration() {
        if (currentPaymentId != null) {
            expirePaymentInFirestore(currentPaymentId!!)
        }
        clearPendingPayment()
        binding.cardVipInfo.visibility = View.VISIBLE
        binding.layoutPaymentInstruction.visibility = View.GONE
        binding.btnPay.isEnabled = true
        Toast.makeText(this, "Mã QR thanh toán đã hết hạn. Vui lòng tạo lại.", Toast.LENGTH_LONG).show()
    }

    private fun createPaymentRequest() {
        val user = authRepository.getCurrentUser() ?: return
        val cachedProfile = UserCache.getProfile(this)
        
        binding.progressBar.visibility = View.VISIBLE
        binding.btnPay.isEnabled = false

        val paymentId = UUID.randomUUID().toString()
        // Ensure transferContent matches VIP_[A-Z0-9]+
        val shortId = paymentId.replace("-", "").take(6).uppercase()
        val transferContent = "VIP_$shortId"
        
        val now = System.currentTimeMillis()
        val expiresAt = now + EXPIRATION_TIME

        val paymentData = hashMapOf(
            "paymentId" to paymentId,
            "userId" to user.uid,
            "userEmail" to (user.email ?: ""),
            "userName" to (cachedProfile?.displayName ?: user.displayName ?: ""),
            "plan" to "monthly",
            "amount" to VIP_PRICE,
            "transferContent" to transferContent,
            "status" to "pending",
            "provider" to "sepay",
            "createdAt" to FieldValue.serverTimestamp(),
            "createdAtMillis" to now,
            "expiresAt" to expiresAt,
            "paidAt" to null,
            "userMarkedPaid" to false
        )

        firestore.collection("vip_payments").document(paymentId)
            .set(paymentData)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                currentPaymentId = paymentId
                expiresAtMillis = expiresAt
                savePendingPayment(paymentId, transferContent, expiresAt)
                showPaymentInstruction(transferContent)
                listenToPaymentStatus(paymentId)
                startCountDown(expiresAt)
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                binding.btnPay.isEnabled = true
                Toast.makeText(this, getString(R.string.state_error) + ": ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showPaymentInstruction(content: String) {
        binding.cardVipInfo.visibility = View.GONE
        binding.layoutPaymentInstruction.visibility = View.VISIBLE
        
        // Update instruction text with real info
        binding.tvPaymentInfo.text = getString(R.string.vip_bank) + ": $BANK_NAME\n" +
                getString(R.string.vip_account_number) + ": $BANK_ACCOUNT_NUMBER\n" +
                getString(R.string.vip_account_holder) + ": $BANK_ACCOUNT_HOLDER\n" +
                getString(R.string.vip_amount) + ": 20.000đ"
        binding.tvTransferContent.text = getString(R.string.vip_transfer_content) + ": $content"
        
        // Generate SePay QR URL (VietQR standard)
        // Format: https://qr.sepay.vn/img?acc=ACCOUNT&bank=BANK&amount=AMOUNT&des=CONTENT
        try {
            val encodedContent = URLEncoder.encode(content, "UTF-8")
            val qrUrl = "https://qr.sepay.vn/img?acc=$BANK_ACCOUNT_NUMBER&bank=$BANK_CODE&amount=$VIP_PRICE&des=$encodedContent"
            
            com.bumptech.glide.Glide.with(this)
                .load(qrUrl)
                .placeholder(android.R.drawable.progress_horizontal)
                .error(android.R.drawable.ic_dialog_alert)
                .into(binding.ivQrCode)
        } catch (e: Exception) {
            Toast.makeText(this, "Không thể tải mã QR", Toast.LENGTH_SHORT).show()
        }
    }

    private fun markAsPaid() {
        val paymentId = currentPaymentId ?: return
        
        if (System.currentTimeMillis() > expiresAtMillis) {
            handlePaymentExpiration()
            return
        }

        binding.btnMarkedPaid.isEnabled = false
        
        firestore.collection("vip_payments").document(paymentId)
            .update(
                "userMarkedPaid", true,
                "markedPaidAt", FieldValue.serverTimestamp()
            )
            .addOnSuccessListener {
                Toast.makeText(this, getString(R.string.vip_request_recorded), Toast.LENGTH_LONG).show()
            }
    }

    private fun listenToPaymentStatus(paymentId: String) {
        paymentListener?.remove()
        paymentListener = firestore.collection("vip_payments").document(paymentId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener
                
                if (snapshot != null && snapshot.exists()) {
                    val status = snapshot.getString("status")
                    if (status == "paid") {
                        clearPendingPayment()
                        Toast.makeText(this, getString(R.string.vip_payment_success), Toast.LENGTH_LONG).show()
                        // Sync profile immediately to update local cache
                        val user = authRepository.getCurrentUser()
                        if (user != null) {
                            refreshProfile(user.uid)
                        }
                        finish()
                    } else if (status == "rejected" || status == "expired") {
                        clearPendingPayment()
                        if (status == "rejected") {
                            Toast.makeText(this, getString(R.string.vip_payment_rejected), Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(this, "Mã QR đã hết hạn. Vui lòng tạo lại.", Toast.LENGTH_LONG).show()
                        }
                        binding.btnPay.isEnabled = true
                        binding.cardVipInfo.visibility = View.VISIBLE
                        binding.layoutPaymentInstruction.visibility = View.GONE
                    }
                }
            }
    }

    private fun refreshProfile(uid: String) {
        lifecycleScope.launchWhenStarted {
            val user = authRepository.getCurrentUser()
            if (user != null) {
                authRepository.createProfileIfNeeded(user)
                authRepository.getUserProfile(uid, this@VipActivity)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        paymentListener?.remove()
        countDownTimer?.cancel()
    }
}
