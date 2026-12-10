package com.chathala.hala.feature.userprofile.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class UserProfileResponse(
    val success: Boolean,
    val message: String? = null,
    val data: UserProfileWrapper? = null
)

@JsonClass(generateAdapter = true)
data class UserProfileWrapper(
    val user: UserProfile? = null
)

@JsonClass(generateAdapter = true)
data class UserProfile(
    @Json(name = "_id") val id: String,
    val name: String? = null,
    val profileImage: String? = null,
    val photos: List<ProfilePhoto> = emptyList(),
    val birthDate: String? = null,
    val gender: String? = null,
    val country: String? = null,
    val bio: String? = null,
    /** مفاتيح الاهتمامات (`football`)؛ الأسماء تُترجَم عبر InterestsCatalog. */
    val interests: List<String> = emptyList(),
    val isOnline: Boolean? = null,
    val lastLogin: String? = null,
    val isPremium: Boolean? = null,
    val isActive: Boolean? = null,
    /** يرجّعه الخادم = true للحساب الموقوف بالكامل (بيانات مقنّعة) → نخفي أزرار التفاعل. */
    val isSuspendedAccount: Boolean? = null,
    val verification: ProfileVerification? = null,
    val distance: Double? = null,
    val joinDate: String? = null,
    val acceptingRequests: Boolean? = null,
    val premiumOnlyRequests: Boolean? = null,
    val likedYou: Boolean? = null,
    /** هل أعجبتُ به سابقاً — ليبدأ القلب بحالته الصحيحة. */
    val isLiked: Boolean? = null,
    /** يصل للمشرفين وحدهم — منه شارة الحساب الرسمي. */
    val role: String? = null,
    val profileCover: com.chathala.hala.feature.profile.cover.ProfileCover? = null,
    /** يصل حتى مع إخفاء العمر: المخفيّ هو الرقم وحده. */
    val birthDayMonth: BirthDayMonth? = null,
    val isBirthdayToday: Boolean? = null,
    val prompts: List<ProfilePrompt>? = null,
    val userStatus: UserStatusLine? = null,
    val mutualFriends: MutualFriends? = null,
    /** minutes / hour / hours / day. */
    val replySpeed: String? = null,
    val userRank: UserRank? = null,
    /** أخفت الإدارة الحساب: الصورة مموّهة والاسم مقنّع من الخادم. */
    val isHidden: Boolean? = null,
    /** مع isSuspendedAccount: أخفاه صاحبه بنفسه لا الإدارة. */
    val isDeactivatedAccount: Boolean? = null
) {
    /** الخادم يرسل الاسم الحقيقي للمخفيّ ويترك إخفاءه للتطبيق. */
    val displayName: String get() =
        if (isHidden == true) com.chathala.hala.core.i18n.S.get(com.chathala.hala.R.string.profile_hidden_user)
        else name?.takeIf { it.isNotBlank() } ?: com.chathala.hala.core.i18n.S.get(com.chathala.hala.R.string.label_user)

    /** الغلاف إن كانت هذه النسخة تعرف رسمه. */
    val visibleCover get() = profileCover?.takeIf { it.isVisible && isHidden != true }

    /** كل الصور بترتيب الـ order + يبدأ بـ profileImage إذا وُجد. */
    val galleryUrls: List<String>
        get() {
            val sorted = photos.sortedBy { it.order ?: 0 }
            val photoUrls = sorted.mapNotNull { it.medium ?: it.original ?: it.thumbnail }
            val main = profileImage?.takeIf { it.isNotBlank() }
            val result = mutableListOf<String>()
            if (main != null) result.add(main)
            photoUrls.forEach { if (it !in result) result.add(it) }
            return result
        }
}

@JsonClass(generateAdapter = true)
data class BirthDayMonth(val day: Int, val month: Int)

/** جواب «سؤال تعارف» — نصّ السؤال باللغتين من الخادم. */
@JsonClass(generateAdapter = true)
data class ProfilePrompt(
    val key: String,
    val question: String? = null,
    val questionEn: String? = null,
    val answer: String? = null
) {
    val localizedQuestion: String get() = com.chathala.hala.core.i18n.S.pick(question.orEmpty(), questionEn ?: question.orEmpty())
}

@JsonClass(generateAdapter = true)
data class UserStatusLine(val text: String? = null, val emoji: String? = null)

@JsonClass(generateAdapter = true)
data class MutualFriends(val count: Int = 0, val users: List<MutualFriend> = emptyList())

@JsonClass(generateAdapter = true)
data class MutualFriend(val id: String, val name: String? = null, val profileImage: String? = null)

@JsonClass(generateAdapter = true)
data class UserRank(val labelAr: String? = null, val labelEn: String? = null, val emoji: String? = null)

@JsonClass(generateAdapter = true)
data class ProfilePhoto(
    val original: String? = null,
    val medium: String? = null,
    val thumbnail: String? = null,
    val order: Int? = 0
)

@JsonClass(generateAdapter = true)
data class ProfileVerification(
    val isVerified: Boolean = false,
    val status: String? = null
)
