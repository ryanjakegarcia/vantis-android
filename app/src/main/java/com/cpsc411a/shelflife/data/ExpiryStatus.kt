package com.cpsc411a.shelflife.data

import java.time.LocalDate

enum class ExpiryStatus { FRESH, EXPIRING_SOON, EXPIRED }

/**
 * Pure business rule shared by every screen: how urgent is this item?
 * Kept free of Android dependencies so it is trivially unit-testable.
 */
fun expiryStatus(expiresOnEpochDay: Long, today: LocalDate, expiringSoonDays: Int): ExpiryStatus {
    val daysLeft = expiresOnEpochDay - today.toEpochDay()
    return when {
        daysLeft < 0 -> ExpiryStatus.EXPIRED
        daysLeft <= expiringSoonDays -> ExpiryStatus.EXPIRING_SOON
        else -> ExpiryStatus.FRESH
    }
}

fun daysUntil(expiresOnEpochDay: Long, today: LocalDate): Long =
    expiresOnEpochDay - today.toEpochDay()

/** Human-readable phrase such as "Expires in 2 days" or "Expired yesterday". */
fun expiryLabel(daysLeft: Long): String = when {
    daysLeft < -1 -> "Expired ${-daysLeft} days ago"
    daysLeft == -1L -> "Expired yesterday"
    daysLeft == 0L -> "Expires today"
    daysLeft == 1L -> "Expires tomorrow"
    else -> "Expires in $daysLeft days"
}
