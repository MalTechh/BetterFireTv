package app.betterfiretv

import app.betterfiretv.sync.Household
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test

class HouseholdTest {
    @Test fun codesAreWellFormedAndNormalizable() {
        repeat(50) {
            val c = Household.newCode()
            assertEquals(9, c.length)
            assertEquals(c, Household.normalize(c.lowercase().replace("-", " ")))
        }
    }

    @Test fun rejectsInvalidCodes() {
        assertNull(Household.normalize("ABC"))
        assertNull(Household.normalize("OOOO-1111")) // ambiguous characters are not in the alphabet
    }

    @Test fun sealRoundTripsAndRejectsWrongKey() {
        val k1 = Household.key("ABCD-EFGH")
        val k2 = Household.key("ABCD-EFGJ")
        val msg = "hello tv".toByteArray()
        assertArrayEquals(msg, Household.open(k1, Household.seal(k1, msg)))
        try { Household.open(k2, Household.seal(k1, msg)); fail("wrong key accepted") } catch (_: Exception) {}
    }

    @Test fun tamperedMessageRejected() {
        val k = Household.key("ABCD-EFGH")
        val sealed = Household.seal(k, "x".repeat(40).toByteArray())
        sealed[20] = (sealed[20].toInt() xor 1).toByte()
        try { Household.open(k, sealed); fail("tampered message accepted") } catch (_: Exception) {}
    }
}
