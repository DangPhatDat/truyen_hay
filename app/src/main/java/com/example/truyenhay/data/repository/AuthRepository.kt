package com.example.truyenhay.data.repository

import com.example.truyenhay.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import android.net.Uri
import android.content.Context
import android.util.Log
import com.example.truyenhay.R
import com.example.truyenhay.util.UserCache
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.SetOptions

class AuthRepository {

    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    fun getCurrentUser(): FirebaseUser? = auth.currentUser

    suspend fun reloadCurrentUser() {
        try {
            auth.currentUser?.reload()?.await()
        } catch (e: Exception) {
            // Bỏ qua lỗi khi tải lại (có thể do ngoại tuyến)
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val result = auth.signInWithEmailAndPassword(email, password).await()
            val user = result.user ?: throw Exception("Đăng nhập thất bại")
            
            // Kiểm tra xác minh email
            val isPasswordProvider = user.providerData.any { it.providerId == "password" }
            if (isPasswordProvider && !user.isEmailVerified) {
                return Result.success(user)
            }
            
            createProfileIfNeeded(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUpWithEmail(email: String, password: String, name: String): Result<FirebaseUser> {
        return try {
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            val user = result.user ?: throw Exception("Đăng ký thất bại")
            
            val profileUpdates = UserProfileChangeRequest.Builder()
                .setDisplayName(name)
                .build()
            user.updateProfile(profileUpdates).await()
            
            user.sendEmailVerification().await()
            
            createProfileIfNeeded(user, name)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendEmailVerification(): Result<Unit> {
        return try {
            auth.currentUser?.sendEmailVerification()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user ?: throw Exception("Đăng nhập Google thất bại")
            createProfileIfNeeded(user)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createProfileIfNeeded(user: FirebaseUser, manualName: String? = null) {
        try {
            Log.d("AuthRepository", "Đảm bảo hồ sơ tồn tại cho UID: ${user.uid}")

            val docRef = firestore.collection("users").document(user.uid)
            val userDoc = docRef.get().await()

            val now = System.currentTimeMillis()
            val photoUrlString = user.photoUrl?.toString()
            val fallbackName = manualName
                ?: user.displayName
                ?: user.email?.substringBefore("@")
                ?: "Người dùng"

            if (!userDoc.exists()) {
                Log.d("AuthRepository", "Thiếu tài liệu hồ sơ, đang tạo mới")

                val profileData = mapOf(
                    "uid" to user.uid,
                    "email" to (user.email ?: ""),
                    "displayName" to fallbackName,
                    "bio" to "Chưa có giới thiệu",
                    "avatarUrl" to (photoUrlString ?: ""),
                    "createdAt" to now,
                    "updatedAt" to now
                )

                docRef.set(profileData, SetOptions.merge()).await()
                Log.d("AuthRepository", "Đã tạo tài liệu hồ sơ thành công")
            } else {
                val data = userDoc.data ?: emptyMap<String, Any>()
                val updates = mutableMapOf<String, Any>()

                if ((data["uid"] as? String).isNullOrBlank()) {
                    updates["uid"] = user.uid
                }

                if ((data["email"] as? String).isNullOrBlank() && !user.email.isNullOrBlank()) {
                    updates["email"] = user.email!!
                }

                if ((data["displayName"] as? String).isNullOrBlank()) {
                    updates["displayName"] = fallbackName
                }

                if ((data["bio"] as? String).isNullOrBlank()) {
                    updates["bio"] = "Chưa có giới thiệu"
                }

                if ((data["avatarUrl"] as? String).isNullOrBlank() && !photoUrlString.isNullOrBlank()) {
                    updates["avatarUrl"] = photoUrlString
                }

                if (!data.containsKey("createdAt")) {
                    updates["createdAt"] = now
                }

                if (updates.isNotEmpty()) {
                    updates["updatedAt"] = now
                    Log.d("AuthRepository", "Đang sửa các trường hồ sơ bị thiếu: ${updates.keys}")
                    docRef.set(updates, SetOptions.merge()).await()
                }
            }
        } catch (e: Exception) {
            Log.e("AuthRepository", "Không thể đảm bảo hồ sơ tồn tại: ${e.message}", e)
        }
    }

    suspend fun getUserProfile(uid: String, context: Context? = null): UserProfile? {
        return try {
            Log.d("AuthRepository", "Đang lấy hồ sơ cho UID: $uid")

            val currentUser = auth.currentUser
            if (currentUser != null && currentUser.uid == uid) {
                createProfileIfNeeded(currentUser)
            }

            val doc = firestore.collection("users").document(uid).get().await()
            val profile = doc.toObject(UserProfile::class.java)

            if (profile != null) {
                if (context != null) {
                    UserCache.saveProfile(context, profile)
                }
                profile
            } else {
                Log.w("AuthRepository", "Tài liệu hồ sơ tồn tại nhưng null hoặc không hợp lệ cho UID: $uid")
                context?.let { UserCache.getProfile(it) }
            }
        } catch (e: Exception) {
            Log.e("AuthRepository", "Lỗi khi lấy hồ sơ từ Firestore: ${e.message}", e)
            context?.let { UserCache.getProfile(it) }
        }
    }

    suspend fun updateUserProfile(uid: String, displayName: String, bio: String, context: Context? = null): Result<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "displayName" to displayName,
                        "bio" to bio,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            
            // Cập nhật bộ nhớ đệm cục bộ
            context?.let {
                UserCache.getProfile(it)?.let { profile ->
                    UserCache.saveProfile(it, profile.copy(displayName = displayName, bio = bio))
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upgradeVip(uid: String): Result<Unit> {
        return try {
            firestore.collection("users").document(uid)
                .update(
                    mapOf(
                        "vip" to true,
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAvatarBase64(
        uid: String,
        avatarBase64: String,
        avatarMimeType: String = "image/jpeg",
        context: Context? = null
    ): Result<Unit> {
        return try {
            val updatedAt = System.currentTimeMillis()
            val data = mapOf(
                "avatarBase64" to avatarBase64,
                "avatarMimeType" to avatarMimeType,
                "avatarUpdatedAt" to updatedAt,
                "updatedAt" to updatedAt
            )
            
            firestore.collection("users").document(uid)
                .set(data, com.google.firebase.firestore.SetOptions.merge()).await()

            // Cập nhật bộ nhớ đệm cục bộ
            context?.let {
                UserCache.getProfile(it)?.let { profile ->
                    UserCache.saveProfile(
                        it, profile.copy(
                            avatarBase64 = avatarBase64,
                            avatarMimeType = avatarMimeType,
                            avatarUpdatedAt = updatedAt,
                            updatedAt = updatedAt
                        )
                    )
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logout(context: Context) {
        // Xóa bộ nhớ đệm cục bộ
        UserCache.clear(context)

        // Đăng xuất  Firebase
        auth.signOut()

        // Đăng xuất  Google để xóa phiên và hiển thị trình chọn tài khoản vào lần tới
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(context.getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        val googleSignInClient = GoogleSignIn.getClient(context, gso)
        
        try {
            googleSignInClient.signOut().await()
        } catch (e: Exception) {
            // khi thất bại, người dùng vẫn được đăng xuất khỏi Firebase
        }
    }
}
