package com.chronoflip.app.phase3

import org.junit.Assert.*
import org.junit.Test

class SyncMergePolicyTest {
    @Test fun newerRevisionWinsAndOutputIsStable() {
        val result = SyncMergePolicy.merge(
            listOf(SyncRecord("b", "old", 1, "phone"), SyncRecord("a", "one", 2, "phone")),
            listOf(SyncRecord("b", "new", 3, "tablet"))
        )
        assertEquals(listOf("a", "b"), result.map { it.id })
        assertEquals("new", result.last().payload)
    }

    @Test fun tombstoneWinsTimestampTie() {
        val result = SyncMergePolicy.merge(
            listOf(SyncRecord("alarm", "active", 100, "phone")),
            listOf(SyncRecord("alarm", null, 100, "tablet", deleted = true))
        )
        assertTrue(result.single().deleted)
    }
}
