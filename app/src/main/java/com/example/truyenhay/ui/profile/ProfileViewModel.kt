package com.example.truyenhay.ui.profile

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.truyenhay.data.model.UserProfile
import com.example.truyenhay.data.repository.AuthRepository
import com.example.truyenhay.ui.base.UiState
import kotlinx.coroutines.launch

class ProfileViewModel : ViewModel() {

    private val authRepository = AuthRepository()
    
    private val _profileState = MutableLiveData<UiState<UserProfile>>()
    val profileState: LiveData<UiState<UserProfile>> = _profileState

    private val _logoutComplete = MutableLiveData<Unit>()
    val logoutComplete: LiveData<Unit> = _logoutComplete

    private val _resetEmailState = MutableLiveData<UiState<Unit>>()
    val resetEmailState: LiveData<UiState<Unit>> = _resetEmailState

    fun loadProfile(context: Context? = null) {
        val currentUser = authRepository.getCurrentUser()
        if (currentUser == null) {
            _profileState.value = UiState.Error("User not logged in")
            return
        }

        _profileState.value = UiState.Loading
        viewModelScope.launch {
            var profile = authRepository.getUserProfile(currentUser.uid, context)
            
            if (profile == null) {
                // Failsafe: if profile doc is missing or network error occurred (and no cache), 
                // try to create/ensure it exists and fetch again
                authRepository.createProfileIfNeeded(currentUser)
                profile = authRepository.getUserProfile(currentUser.uid, context)
            }

            if (profile != null) {
                _profileState.postValue(UiState.Success(profile))
            } else {
                val errorMsg = if (context != null) {
                    val availability = com.google.android.gms.common.GoogleApiAvailability.getInstance()
                    val resultCode = availability.isGooglePlayServicesAvailable(context)
                    if (resultCode != com.google.android.gms.common.ConnectionResult.SUCCESS) {
                        "Google Play Services error: ${availability.getErrorString(resultCode)}"
                    } else {
                        "Không tìm thấy hồ sơ (Lỗi Firestore)"
                    }
                } else {
                    "Profile not found"
                }
                _profileState.postValue(UiState.Error(errorMsg))
            }
        }
    }

    fun updateProfile(displayName: String, bio: String, context: Context? = null) {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        viewModelScope.launch {
            val result = authRepository.updateUserProfile(uid, displayName, bio, context)
            if (result.isSuccess) {
                loadProfile(context)
            }
        }
    }

    fun upgradeVip() {
        val uid = authRepository.getCurrentUser()?.uid ?: return
        viewModelScope.launch {
            val result = authRepository.upgradeVip(uid)
            if (result.isSuccess) {
                loadProfile()
            }
        }
    }

    fun logout(context: Context) {
        viewModelScope.launch {
            authRepository.logout(context)
            _logoutComplete.postValue(Unit)
        }
    }

    fun sendPasswordResetEmail() {
        val user = authRepository.getCurrentUser()
        val email = user?.email
        if (email.isNullOrBlank()) {
            _resetEmailState.value = UiState.Error("Không tìm thấy địa chỉ email")
            return
        }

        _resetEmailState.value = UiState.Loading
        viewModelScope.launch {
            val result = authRepository.sendPasswordResetEmail(email)
            if (result.isSuccess) {
                _resetEmailState.postValue(UiState.Success(Unit))
            } else {
                _resetEmailState.postValue(UiState.Error(result.exceptionOrNull()?.message ?: "Lỗi khi gửi email"))
            }
        }
    }
}
