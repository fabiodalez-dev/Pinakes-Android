package com.pinakes.app

import com.pinakes.app.data.model.SyncResult
import com.pinakes.app.data.network.ApiResult
import com.pinakes.app.data.network.ErrorCodes
import com.pinakes.app.ui.screens.staff.content.syncCoverPages
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CoverPagesTest {
    @Test fun followsEvenEmptyWindowsAndTotalsEveryBatch() = runBlocking {
        val cursors = mutableListOf<Int>()
        val result = syncCoverPages(SyncResult(), { after ->
            cursors.add(after)
            ApiResult.Success(when (after) {
                0 -> SyncResult(4, 0, 1, 5, 50)
                50 -> SyncResult(nextAfter = 80)
                else -> SyncResult(1, 2, 0, 1)
            })
        }) {}
        assertEquals(listOf(0, 50, 80), cursors)
        assertEquals(ApiResult.Success(SyncResult(5, 2, 1, 6)), result)
    }

    @Test fun failedPageResumesWithoutRepeatingSuccessfulOnes() = runBlocking {
        var saved = SyncResult()
        val failure = ApiResult.Failure(ErrorCodes.NETWORK, "")
        assertEquals(failure, syncCoverPages(saved, { after ->
            if (after == 0) ApiResult.Success(SyncResult(5, total = 5, nextAfter = 23)) else failure
        }) { saved = it })
        val result = syncCoverPages(saved, { after ->
            assertEquals(23, after)
            ApiResult.Success(SyncResult(2, total = 2))
        }) {}
        assertEquals(ApiResult.Success(SyncResult(7, total = 7)), result)
    }

    @Test fun repeatedCursorStopsAndOldServersFinishInOneCall() = runBlocking {
        val stuck = SyncResult(nextAfter = 3)
        assertTrue(syncCoverPages(stuck, { ApiResult.Success(stuck) }) {} is ApiResult.Failure)
        val old = ApiResult.Success(SyncResult(8, total = 9))
        assertEquals(old, syncCoverPages(SyncResult(), { old }) {})
    }
}
