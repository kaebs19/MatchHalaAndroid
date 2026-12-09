package com.chathala.hala.feature.auth.data

/** بيانات شاشة «حسابك مخفي» من ردّ ACCOUNT_HIDDEN — في الذاكرة فقط لأن فيها رمز إعادة التنشيط. */
data class HiddenAccountInfo(
    val reactivationToken: String,
    val user: AuthUser?,
    val hiddenAt: String?
)

object HiddenAccountGate {
    @Volatile
    var info: HiddenAccountInfo? = null
}
