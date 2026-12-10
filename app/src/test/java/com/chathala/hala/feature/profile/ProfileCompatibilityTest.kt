package com.chathala.hala.feature.profile

import com.chathala.hala.feature.profile.cover.CoverBackdrops
import com.chathala.hala.feature.profile.cover.ProfileCover
import com.chathala.hala.feature.profile.cover.SeededRandom
import com.chathala.hala.feature.userprofile.data.ProfileCompatibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCompatibilityTest {
    private fun compute(
        mine: List<String> = emptyList(), myAge: Int? = null, myCountry: String? = null,
        theirs: List<String> = emptyList(), age: Int? = null, country: String? = null, km: Double? = null
    ) = ProfileCompatibility.compute(mine, myAge, myCountry, theirs, age, country, km)

    @Test fun `no interests and no age of mine gives no number`() =
        assertNull(compute(theirs = listOf("music"), age = 25, country = "SA", km = 3.0))

    @Test fun `perfect match is capped at 98`() =
        assertEquals(98, compute(listOf("a", "b"), 25, "sa", listOf("a", "b"), 25, "SA", 2.0)!!.percent)

    @Test fun `everything unknown about them stays near half`() {
        // 22 + 12 + 10 + 5
        assertEquals(49, compute(myAge = 25)!!.percent)
    }

    @Test fun `worst case is floored at 20`() {
        // 10 + 3 + 3 + 4 = 20
        val c = compute(listOf("a"), 20, "SA", listOf("b"), 60, "MA", 5000.0)!!
        assertEquals(20, c.percent)
        assertTrue(c.shared.isEmpty())
        assertFalse(c.sameCountry)
    }

    @Test fun `shared ratio uses the shorter list`() {
        // 10+35 + 20 + 16 + 10 = 91
        val c = compute(listOf("a"), 25, "SA", listOf("b", "a", "c"), 29, "SA", 20.0)!!
        assertEquals(91, c.percent)
        assertEquals(listOf("a"), c.shared)
        assertEquals(4, c.ageDifference)
    }

    @Test fun `unknown preset without photo shows no cover`() {
        assertFalse(ProfileCover(preset = "fromTheFuture").isVisible)
        assertTrue(ProfileCover(preset = "eid").isVisible)
        assertTrue(ProfileCover(photo = "https://x/y.jpg").isVisible)
    }

    @Test fun `38 presets with unique ids`() {
        assertEquals(38, CoverBackdrops.all.size)
        assertEquals(38, CoverBackdrops.all.map { it.id }.toSet().size)
    }

    @Test fun `seeded random is repeatable and within range`() {
        val a = SeededRandom("hearts")
        val b = SeededRandom("hearts")
        repeat(200) {
            val x = a.next()
            assertEquals(x, b.next(), 0f)
            assertTrue(x in 0f..1f)
        }
    }
}
