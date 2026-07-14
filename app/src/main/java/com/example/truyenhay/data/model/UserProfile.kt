package com.example.truyenhay.data.model

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val avatarUrl: String? = null,
    val avatarBase64: String? = null,
    val avatarMimeType: String? = null,
    val avatarUpdatedAt: Long? = null,
    val bio: String = "",
    val vip: Boolean = false,
    val vipPlan: String? = null,
    val vipStartAt: Long? = null,
    val vipExpireAt: Long? = null,
    val vipUpdatedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun isVipActive(): Boolean {
        if (!vip) return false
        val expireAt = vipExpireAt ?: return true // If no expire date, assume permanent
        return expireAt > System.currentTimeMillis()
    }
}
