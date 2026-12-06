package com.chronoflip.app.phase3

/** Stable conflict policy for records mirrored across devices. A deletion tombstone wins
 * over an older edit; otherwise the greatest revision timestamp wins, with deviceId as tie-break.
 */
data class SyncRecord<T>(
    val id: String,
    val payload: T?,
    val updatedAtEpochMs: Long,
    val deviceId: String,
    val deleted: Boolean = false
)

object SyncMergePolicy {
    fun <T> merge(local: List<SyncRecord<T>>, remote: List<SyncRecord<T>>): List<SyncRecord<T>> {
        return (local + remote)
            .groupBy { it.id }
            .map { (_, versions) ->
                versions.maxWithOrNull(
                    compareBy<SyncRecord<T>> { it.updatedAtEpochMs }
                        .thenBy { it.deleted }
                        .thenBy { it.deviceId }
                )!!
            }
            .sortedBy { it.id }
    }
}
