package com.pocketforge.core.model

import java.time.Duration
import java.time.Instant

sealed interface ModelCacheState {
    data object Empty : ModelCacheState
    data class Fresh(val fetchedAt: Instant) : ModelCacheState
    data class Stale(val fetchedAt: Instant) : ModelCacheState
}

object ModelCachePolicy {
    private val timeToLive: Duration = Duration.ofHours(1)

    fun isFresh(fetchedAt: Instant, now: Instant): Boolean =
        Duration.between(fetchedAt, now) < timeToLive

    fun stateFor(fetchedAt: Instant?, baseUrlMatches: Boolean, now: Instant): ModelCacheState {
        if (fetchedAt == null || !baseUrlMatches) return ModelCacheState.Empty
        return if (isFresh(fetchedAt, now)) {
            ModelCacheState.Fresh(fetchedAt)
        } else {
            ModelCacheState.Stale(fetchedAt)
        }
    }
}
