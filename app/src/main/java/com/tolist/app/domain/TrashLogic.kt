package com.tolist.app.domain

/**
 * The Trash retention rules: a deleted task stays in the Trash for 30 days
 * and is purged at app start once that window has passed.
 */
object TrashLogic {
    const val RETENTION_DAYS = 30L
    const val RETENTION_MS = RETENTION_DAYS * 24L * 60L * 60L * 1000L

    /** Rows deleted at or before this moment are past the retention window. */
    fun expiryCutoff(nowEpochMs: Long): Long = nowEpochMs - RETENTION_MS

    /** A live row (0) never expires, and a deletion exactly 30 days old does. */
    fun isExpired(deletedAtEpochMs: Long, nowEpochMs: Long): Boolean =
        deletedAtEpochMs > 0L && deletedAtEpochMs <= expiryCutoff(nowEpochMs)

    /** The ids of [rows], given as id to deletedAtEpochMs pairs, that are expired. */
    fun expiredIds(rows: List<Pair<Long, Long>>, nowEpochMs: Long): List<Long> =
        rows.filter { isExpired(it.second, nowEpochMs) }.map { it.first }
}
