package com.chathala.hala.feature.profile.data

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.network.ApiService
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.network.safeApiCall
import com.chathala.hala.core.storage.TokenStorage
import kotlinx.coroutines.flow.first
import okhttp3.MultipartBody

class ProfileRepository(
    private val api: ApiService = ApiClient.service,
    private val storage: TokenStorage
) {

    suspend fun fetchInterests(): NetworkResult<List<Interest>> =
        safeApiCall {
            api.getInterests().data.also { InterestsCatalog.update(it) }
        }

    suspend fun updateProfile(request: UpdateProfileRequest): NetworkResult<String> =
        safeApiCall {
            val token = storage.token.first()
                ?: throw IllegalStateException(S.get(R.string.err_no_session_signin))
            val resp = api.updateProfile(bearer = "Bearer $token", body = request)
            S.serverOr(resp.message, R.string.profile_data_updated)
        }

    suspend fun fetchStats(): NetworkResult<MyStatsData> =
        safeApiCall {
            val token = storage.token.first()
                ?: throw IllegalStateException(S.get(R.string.err_no_session_signin))
            api.getMyStats(bearer = "Bearer $token").data ?: MyStatsData()
        }

    suspend fun uploadProfileImage(part: MultipartBody.Part, nudityConfirmed: Boolean = false): NetworkResult<String> =
        safeApiCall {
            val token = storage.token.first()
                ?: throw IllegalStateException(S.get(R.string.err_no_session_signin))
            val resp = api.uploadProfileImage(
                bearer = "Bearer $token",
                profileImage = part,
                nudityConfirmed = if (nudityConfirmed) com.chathala.hala.core.util.MediaUploadHelper.plainText("1") else null
            )
            S.serverOr(resp.message, R.string.profile_photo_uploaded)
        }

    suspend fun deleteProfileImage(): NetworkResult<String> =
        safeApiCall {
            val token = storage.token.first()
                ?: throw IllegalStateException(S.get(R.string.auth_no_active_session))
            val resp = api.deleteProfileImage(bearer = "Bearer $token")
            S.serverOr(resp.message, R.string.profile_photo_deleted)
        }
}
