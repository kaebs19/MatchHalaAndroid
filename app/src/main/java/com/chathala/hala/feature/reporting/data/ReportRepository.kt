package com.chathala.hala.feature.reporting.data

import com.chathala.hala.core.i18n.S
import com.chathala.hala.R

import com.chathala.hala.core.network.ApiClient
import com.chathala.hala.core.network.ApiService
import com.chathala.hala.core.network.NetworkResult
import com.chathala.hala.core.network.safeApiCall
import com.chathala.hala.core.storage.TokenStorage
import kotlinx.coroutines.flow.first

class ReportRepository(
    private val api: ApiService = ApiClient.service,
    private val tokenStorage: TokenStorage
) {
    /** من أبلغتُ عنهم في هذه الجلسة — لا ننتظر الخادم بعد بلاغ ناجح. */
    private val reported = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    fun clear() = reported.clear()

    /**
     * سبب منع البلاغ عن [userId]، أو null إن كان مسموحاً. فشل السؤال أو تأخّره لا يمنع
     * البلاغ — الإرسال نفسه يفحص التكرار في الخادم.
     */
    suspend fun denialReason(userId: String): String? {
        if (userId in reported) return S.get(R.string.report_already_sent)
        val result = kotlinx.coroutines.withTimeoutOrNull(GATE_TIMEOUT_MS) {
            safeApiCall { api.reportStatus(bearer(), userId).data }
        }
        val status = (result as? NetworkResult.Success)?.data ?: return null
        if (status.canReport) return null
        return when (status.state) {
            "unavailable" -> S.get(R.string.report_target_unavailable)
            "cooldown" -> S.get(R.string.report_cooldown)
            else -> {
                reported.add(userId)
                S.get(R.string.report_already_sent)
            }
        }
    }

    suspend fun reportUser(
        userId: String,
        reason: ReportReason,
        description: String? = null,
        messageId: String? = null,
        storyId: String? = null
    ): NetworkResult<String> = safeApiCall {
        val resp = api.reportUser(
            bearer = bearer(),
            body = CreateReportRequest(
                reportedUser = userId,
                reason = reason.apiValue,
                description = description?.takeIf { it.isNotBlank() },
                messageId = messageId,
                storyId = storyId
            )
        )
        reported.add(userId)
        S.serverOr(resp.message, R.string.report_sent)
    }

    private companion object {
        const val GATE_TIMEOUT_MS = 4_000L
    }

    private suspend fun bearer(): String {
        val token = tokenStorage.token.first()
            ?: throw IllegalStateException(S.get(R.string.auth_no_active_session))
        return "Bearer $token"
    }
}
