package com.pocketforge.data.models

/**
 * Runs cache writes atomically. Production wraps Room's `withTransaction`;
 * tests pass the block through untouched.
 */
fun interface ModelCacheTransactor {
    suspend fun <T> inTransaction(block: suspend () -> T): T
}
