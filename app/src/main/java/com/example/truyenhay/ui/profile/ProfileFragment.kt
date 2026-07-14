package com.example.truyenhay.ui.profile

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.bumptech.glide.Glide
import com.example.truyenhay.R
import com.google.firebase.auth.FirebaseAuth
import com.example.truyenhay.databinding.FragmentProfileBinding
import com.example.truyenhay.data.model.UserProfile
import com.example.truyenhay.ui.base.UiState
import com.example.truyenhay.ui.settings.SettingsActivity
import com.example.truyenhay.ui.auth.LoginActivity
import com.example.truyenhay.ui.vip.VipActivity
import java.text.SimpleDateFormat
import java.util.*

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupClickListeners()
        observeViewModel()
        viewModel.loadProfile(requireContext())
    }


    private fun setupClickListeners() {
        binding.profileAvatar.setOnClickListener {
            val intent = Intent(requireContext(), ProfileInfoActivity::class.java)
            startActivity(intent)
        }
        binding.btnUpgradeVip.setOnClickListener {
            startActivity(Intent(requireContext(), VipActivity::class.java))
        }
        binding.btnProfileInfo.setOnClickListener {
            val intent = Intent(requireContext(), ProfileInfoActivity::class.java)
            startActivity(intent)
        }
        binding.btnSettings.setOnClickListener {
            val intent = Intent(requireContext(), SettingsActivity::class.java)
            startActivity(intent)
        }
        binding.btnChangePassword.setOnClickListener {
            handleChangePassword()
        }
        binding.btnLogout.setOnClickListener {
            viewModel.logout(requireContext())
        }
    }

    override fun onResume() {
        super.onResume()
        context?.let { viewModel.loadProfile(it) }
    }

    private fun observeViewModel() {
        viewModel.profileState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Success -> updateUI(state.data)
                is UiState.Error -> {
                    Log.e("ProfileFragment", "Lỗi khi tải hồ sơ: ${state.message}")
                    Toast.makeText(context, state.message, Toast.LENGTH_SHORT).show()
                }
                is UiState.Loading -> {
                    // Có thể hiển thị thanh tiến trình nếu cần
                }
                else -> {}
            }
        }

        viewModel.logoutComplete.observe(viewLifecycleOwner) {
            val intent = Intent(requireContext(), LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            activity?.finish()
        }

        viewModel.resetEmailState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is UiState.Success -> {
                    Toast.makeText(requireContext(), getString(R.string.auth_password_reset_sent), Toast.LENGTH_LONG).show()
                }
                is UiState.Error -> {
                    Toast.makeText(requireContext(), state.message, Toast.LENGTH_LONG).show()
                }
                else -> {}
            }
        }
    }

    private fun updateUI(profile: UserProfile) {
        Log.d("ProfileFragment", "Đang cập nhật giao diện với hồ sơ: name=${profile.displayName}, bio=${profile.bio}")
        
        val firebaseUser = FirebaseAuth.getInstance().currentUser
        
        // Cơ chế dự phòng cho tên hiển thị: Firestore -> Firebase Auth -> Email -> Mặc định
        val finalName = profile.displayName.ifEmpty { 
            firebaseUser?.displayName?.ifEmpty { null } ?: firebaseUser?.email ?: getString(R.string.profile_name_new)
        }
        binding.profileName.text = finalName
        
        binding.profileBio.text = profile.bio.ifEmpty { getString(R.string.profile_bio_empty) }

        // Cập nhật trạng thái VIP
        if (profile.isVipActive()) {
            binding.btnUpgradeVip.text = getString(R.string.profile_vip_active)
            binding.btnUpgradeVip.isEnabled = false
            binding.btnUpgradeVip.alpha = 0.7f
            
            profile.vipExpireAt?.let {
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN"))
                val dateStr = sdf.format(Date(it))
                binding.profileVipStatus.text = getString(R.string.profile_expires, dateStr)
                binding.profileVipStatus.visibility = View.VISIBLE
            }
        } else {
            binding.btnUpgradeVip.text = getString(R.string.profile_upgrade_vip)
            binding.btnUpgradeVip.isEnabled = true
            binding.btnUpgradeVip.alpha = 1.0f
            binding.profileVipStatus.visibility = View.GONE
        }

        val context = context ?: return
        
        // Thứ tự ưu tiên hiển thị ảnh đại diện: Base64 -> Firestore URL -> Auth URL -> Mặc định
        if (!profile.avatarBase64.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(profile.avatarBase64, Base64.NO_WRAP)
                Glide.with(context)
                    .load(bytes)
                    .placeholder(R.drawable.ic_person)
                    .error(R.drawable.ic_person)
                    .circleCrop()
                    .into(binding.profileAvatar)
            } catch (e: Exception) {
                Log.e("ProfileFragment", "Giải mã ảnh đại diện Base64 thất bại", e)
                loadFallbackAvatar(profile, context)
            }
        } else {
            loadFallbackAvatar(profile, context)
        }
    }

    private fun loadFallbackAvatar(profile: UserProfile, context: android.content.Context) {
        val firebaseUser = FirebaseAuth.getInstance().currentUser
        val avatarUrl = profile.avatarUrl ?: firebaseUser?.photoUrl?.toString()

        if (!avatarUrl.isNullOrBlank()) {
            Glide.with(context)
                .load(avatarUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .circleCrop()
                .into(binding.profileAvatar)
        } else {
            binding.profileAvatar.setImageResource(R.drawable.ic_person)
        }
    }

    private fun showVipUpgradeDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.title_vip))
            .setMessage(getString(R.string.detail_vip_required_msg))
            .setPositiveButton(getString(R.string.action_confirm)) { _, _ ->
                Toast.makeText(context, getString(R.string.msg_feature_developing), Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(getString(R.string.action_cancel), null)
            .show()
    }

    private fun handleChangePassword() {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        val isGoogleUser = user.providerData.any { it.providerId == "google.com" }

        if (isGoogleUser) {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.profile_account_google_title))
                .setMessage(getString(R.string.profile_account_google_msg))
                .setPositiveButton(getString(R.string.action_ok), null)
                .show()
        } else {
            AlertDialog.Builder(requireContext())
                .setTitle(getString(R.string.profile_change_password))
                .setMessage(getString(R.string.auth_forgot_password_msg, user.email))
                .setPositiveButton(getString(R.string.auth_email_verification_resend)) { _, _ ->
                    viewModel.sendPasswordResetEmail()
                }
                .setNegativeButton(getString(R.string.action_cancel), null)
                .show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
