package com.github.deadknight.aaproxycompanion.car.wasmui

/** A successful registry/key snapshot is authoritative; a failed describe is not. */
internal fun <T> reconcileUiDiscovery(
    previous: List<T>,
    eligibleIdentities: List<String>,
    refreshed: Map<String, T>,
    identity: (T) -> String
): List<T> {
    val cached = previous.associateBy(identity)
    return eligibleIdentities.distinct().mapNotNull { refreshed[it] ?: cached[it] }
}
