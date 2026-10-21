package com.cpsc411a.shelflife

import com.cpsc411a.shelflife.data.ExpiryStatus
import com.cpsc411a.shelflife.data.expiryLabel
import com.cpsc411a.shelflife.data.expiryStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ExpiryStatusTest {

    private val today = LocalDate.of(2026, 10, 20)
    private fun day(offset: Long) = today.toEpochDay() + offset

    @Test
    fun `item past its date is expired`() {
        assertEquals(ExpiryStatus.EXPIRED, expiryStatus(day(-1), today, 3))
    }

    @Test
    fun `item expiring today counts as expiring soon`() {
        assertEquals(ExpiryStatus.EXPIRING_SOON, expiryStatus(day(0), today, 3))
    }

    @Test
    fun `item inside the window is expiring soon`() {
        assertEquals(ExpiryStatus.EXPIRING_SOON, expiryStatus(day(3), today, 3))
    }

    @Test
    fun `item outside the window is fresh`() {
        assertEquals(ExpiryStatus.FRESH, expiryStatus(day(4), today, 3))
    }

    @Test
    fun `window setting changes the boundary`() {
        assertEquals(ExpiryStatus.FRESH, expiryStatus(day(4), today, 3))
        assertEquals(ExpiryStatus.EXPIRING_SOON, expiryStatus(day(4), today, 7))
    }

    @Test
    fun `labels read naturally`() {
        assertEquals("Expired 2 days ago", expiryLabel(-2))
        assertEquals("Expired yesterday", expiryLabel(-1))
        assertEquals("Expires today", expiryLabel(0))
        assertEquals("Expires tomorrow", expiryLabel(1))
        assertEquals("Expires in 5 days", expiryLabel(5))
    }
}
