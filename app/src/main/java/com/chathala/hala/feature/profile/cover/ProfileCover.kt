package com.chathala.hala.feature.profile.cover

import com.chathala.hala.R
import com.chathala.hala.core.i18n.S
import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.network.safeApiCall
import com.chathala.hala.core.storage.TokenStorage
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part

/** غلاف الملف كما يراه الآخرون: جاهز مجاني، أو صورة/حركة لهلا+ (الخادم يُسقطهما لغير المشترك). */
@JsonClass(generateAdapter = true)
data class ProfileCover(
    val preset: String? = null,
    val photo: String? = null,
    val animated: Boolean? = null
) {
    val backdrop: CoverBackdrop? get() = CoverBackdrops.byId(preset)

    /** جاهز لا تعرفه هذه النسخة بلا صورة = كأن لا غلاف. */
    val isVisible: Boolean get() = !photo.isNullOrBlank() || backdrop != null
}

@JsonClass(generateAdapter = true)
data class ProfileCoverData(val cover: ProfileCover? = null)

@JsonClass(generateAdapter = true)
data class ProfileCoverResponse(val success: Boolean = false, val data: ProfileCoverData? = null)

@JsonClass(generateAdapter = true)
data class SaveCoverRequest(val preset: String, val animated: Boolean)

/** من أعجب بي (هلا+) — `GET /api/swipes/likes-me`. */
@JsonClass(generateAdapter = true)
data class LikesMeResponse(val success: Boolean = false, val data: LikesMeData? = null)

@JsonClass(generateAdapter = true)
data class LikesMeData(val likes: List<LikeMeItem> = emptyList())

@JsonClass(generateAdapter = true)
data class LikeMeItem(val user: LikeMeUser)

@JsonClass(generateAdapter = true)
data class LikeMeUser(
    @Json(name = "_id") val id: String,
    val name: String? = null,
    val profileImage: String? = null,
    val age: Int? = null,
    val isOnline: Boolean? = null,
    /** موقوف أو أخفى حسابه — لا يُعرض في الشبكة. */
    val isSuspendedAccount: Boolean? = null
)

interface ProfileExtrasApi {
    @GET("api/mobile/profile-cover")
    suspend fun cover(@Header("Authorization") bearer: String): ProfileCoverResponse

    @PUT("api/mobile/profile-cover")
    suspend fun saveCover(@Header("Authorization") bearer: String, @Body body: SaveCoverRequest): ProfileCoverResponse

    @DELETE("api/mobile/profile-cover")
    suspend fun removeCover(@Header("Authorization") bearer: String): ProfileCoverResponse

    @Multipart
    @POST("api/mobile/profile-cover/photo")
    suspend fun uploadCover(@Header("Authorization") bearer: String, @Part photo: MultipartBody.Part): ProfileCoverResponse

    @GET("api/swipes/likes-me")
    suspend fun likesMe(@Header("Authorization") bearer: String): LikesMeResponse
}

class ProfileExtrasRepository(
    private val api: ProfileExtrasApi = ApiClient.profileExtrasService,
    private val tokens: TokenStorage
) {
    private val _cover = MutableStateFlow<ProfileCover?>(null)

    /** غلافي كما يراه الآخرون. */
    val cover: StateFlow<ProfileCover?> = _cover.asStateFlow()

    suspend fun refreshCover(): NetworkResult<ProfileCover?> = change { api.cover(it) }

    suspend fun savePreset(id: String, animated: Boolean): NetworkResult<ProfileCover?> =
        change { api.saveCover(it, SaveCoverRequest(id, animated)) }

    suspend fun removeCover(): NetworkResult<ProfileCover?> = change { api.removeCover(it) }

    /** هلا+ وحده؛ الخادم يفحص العُري ويرفض بنصّه (422). */
    suspend fun uploadCover(jpeg: ByteArray): NetworkResult<ProfileCover?> = change {
        val body = jpeg.toRequestBody("image/jpeg".toMediaTypeOrNull())
        api.uploadCover(it, MultipartBody.Part.createFormData("coverPhoto", "cover.jpg", body))
    }

    suspend fun likesMe(): NetworkResult<List<LikeMeUser>> = safeApiCall {
        api.likesMe(bearer()).data?.likes.orEmpty().map { it.user }.filter { it.isSuspendedAccount != true }
    }

    fun clear() {
        _cover.value = null
    }

    private suspend fun change(call: suspend (String) -> ProfileCoverResponse): NetworkResult<ProfileCover?> {
        val session = tokens.snapshot()?.sessionId
        val result = safeApiCall<ProfileCover?> { call(bearer()).data?.cover }
        // ردّ وصل بعد الخروج أو تبديل الحساب لا يُعرض غلافاً للحساب الجديد
        if (result is NetworkResult.Success && session == tokens.snapshot()?.sessionId) _cover.value = result.data
        return result
    }

    private suspend fun bearer(): String =
        "Bearer " + (tokens.token.first() ?: throw IllegalStateException(S.get(R.string.auth_no_active_session)))
}
