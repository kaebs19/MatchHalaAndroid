package com.chathala.hala.feature.userprofile.data

import com.chathala.hala.core.util.ProfileFormatter
import com.chathala.hala.feature.user.data.User
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * نسبة التوافق في ملف الآخرين — تُحسب على الجهاز وحده ولا يُرسل منها شيء (نفس أوزان iOS):
 * الاهتمامات 45، العمر 25، المسافة 20، الدولة 10. المجهول يأخذ نحو نصف الوزن كي لا يعاقب
 * الناقص ولا يكافئه.
 */
data class ProfileCompatibility(
    val percent: Int,
    val shared: List<String>,
    /** كلانا اختار اهتمامات — وإلا لا يُذكر السبب. */
    val interestsCompared: Boolean,
    val ageDifference: Int?,
    val distanceKm: Double?,
    val sameCountry: Boolean
) {
    companion object {
        /** null حين لا أملك اهتمامات ولا عمراً: الرقم سيكون تخميناً. */
        fun compute(me: User, them: UserProfile): ProfileCompatibility? = compute(
            myInterests = me.interests,
            myAge = ProfileFormatter.computeAge(me.birthDate),
            myCountry = me.country,
            interests = them.interests,
            age = ProfileFormatter.computeAge(them.birthDate),
            country = them.country,
            distanceKm = them.distance
        )

        internal fun compute(
            myInterests: List<String>,
            myAge: Int?,
            myCountry: String?,
            interests: List<String>,
            age: Int?,
            country: String?,
            distanceKm: Double?
        ): ProfileCompatibility? {
            val mine = myInterests.toSet()
            val theirs = interests.distinct()
            if (mine.isEmpty() && myAge == null) return null

            val shared = theirs.filter { it in mine }
            val compared = mine.isNotEmpty() && theirs.isNotEmpty()
            val interestScore = if (compared) 10 + 35 * min(1.0, shared.size.toDouble() / min(mine.size, theirs.size)) else 22.0

            val diff = if (myAge != null && age != null) abs(myAge - age) else null
            val ageScore = when {
                diff == null -> 12
                diff <= 2 -> 25
                diff <= 5 -> 20
                diff <= 8 -> 14
                diff <= 12 -> 8
                else -> 3
            }
            val distanceScore = when {
                distanceKm == null -> 10
                distanceKm < 10 -> 20
                distanceKm < 50 -> 16
                distanceKm < 200 -> 11
                distanceKm < 1000 -> 6
                else -> 3
            }
            val countriesKnown = !myCountry.isNullOrBlank() && !country.isNullOrBlank()
            val same = countriesKnown && myCountry.equals(country, ignoreCase = true)
            val countryScore = if (!countriesKnown) 5 else if (same) 10 else 4

            return ProfileCompatibility(
                percent = (interestScore + ageScore + distanceScore + countryScore).roundToInt().coerceIn(20, 98),
                shared = shared,
                interestsCompared = compared,
                ageDifference = diff,
                distanceKm = distanceKm,
                sameCountry = same
            )
        }
    }
}
