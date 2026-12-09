package com.pinakes.app

import com.pinakes.app.data.local.toCached
import com.pinakes.app.data.local.toLoanItem
import com.pinakes.app.data.model.LoanItem
import com.pinakes.app.ui.common.StatusMapping
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Since Mobile API 0.9.7 `/me/loans` keeps a pending request whose book was removed from
 * the catalogue, with `title: ""` and no cover, so the reader can still cancel it.
 */
class RemovedBookLoanTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun pendingRequestOfARemovedBookDecodesAndIsFlagged() {
        val loan = json.decodeFromString<LoanItem>(
            """{"id":7,"book_id":42,"title":"","cover_url":null,"status":"pendente","cancellable":true}"""
        )
        assertTrue(StatusMapping.isBookRemoved(loan))
        assertTrue("the request stays cancellable", loan.cancellable)
        assertEquals(42, loan.bookId)
    }

    @Test fun aBookStillInTheCatalogueIsNotFlagged() {
        assertFalse(StatusMapping.isBookRemoved(LoanItem(title = "Il nome della rosa", status = "pendente")))
    }

    @Test fun aBlankTitleIsFlaggedToo() {
        assertTrue(StatusMapping.isBookRemoved(LoanItem(title = "  ", status = "pendente")))
    }

    @Test fun theOfflineCacheKeepsTheRemovedState() {
        val cached = LoanItem(id = 7, bookId = 42, title = "", status = "pendente").toCached("active", 0).toLoanItem()
        assertTrue(StatusMapping.isBookRemoved(cached))
    }
}
