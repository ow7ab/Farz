package com.farz.smartorganizer

import com.farz.smartorganizer.engine.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyUtilsTest {

    @Test
    fun parsesAndFormatsTwoAndThreeDecimalCurrenciesExactly() {
        assertEquals(485075L, MoneyUtils.parseToMinorUnits("4,850.75", "SAR"))
        assertEquals("4,850.75 SAR", MoneyUtils.formatMinor(485075L, 2, "SAR"))

        assertEquals(12345L, MoneyUtils.parseToMinorUnits("12.345", "KWD"))
        assertEquals("12.345 KWD", MoneyUtils.formatMinor(12345L, 3, "KWD"))
    }

    @Test
    fun avoidsFloatingPointDriftWhenSummingMinorUnits() {
        val a = MoneyUtils.parseToMinorUnits("0.10", "USD")!!
        val b = MoneyUtils.parseToMinorUnits("0.20", "USD")!!
        assertEquals(30L, a + b)
        assertEquals("0.30", MoneyUtils.toExactDecimalString(a + b, 2))
    }

    @Test
    fun rejectsNegativeOrInvalidAmountsAndNeutralizesCsvFormulas() {
        assertNull(MoneyUtils.parseToMinorUnits("-10.00", "SAR"))
        assertNull(MoneyUtils.parseToMinorUnits("abc", "SAR"))
        assertEquals("\"'=SUM(A1:A2)\"", MoneyUtils.safeCsvCell("=SUM(A1:A2)"))
    }
}
