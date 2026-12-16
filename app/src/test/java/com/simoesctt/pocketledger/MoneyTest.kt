package com.simoesctt.pocketledger

import com.simoesctt.pocketledger.data.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesMinorUnitsWithoutFloatingPointRounding() {
        assertEquals(12345L, Money.parseMinor("123.45"))
        assertEquals(100L, Money.parseMinor("1"))
        assertEquals(123456L, Money.parseMinor("1,234.56"))
    }

    @Test fun rejectsInvalidAmounts() {
        assertNull(Money.parseMinor("0"))
        assertNull(Money.parseMinor("-2.00"))
        assertNull(Money.parseMinor("1.234"))
        assertNull(Money.parseMinor("abc"))
        assertNull(Money.parseMinor("999999999999999999999999999999.99"))
        assertNull(Money.parseMinor("1."))
    }
}
