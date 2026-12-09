package com.pinakes.app

import com.pinakes.app.data.network.ApiResult
import com.pinakes.app.data.network.ErrorCodes
import com.pinakes.app.ui.screens.detail.bookLoadError
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * An archived title stays in Library while the reader holds its copy or a request on it, and
 * its book page answers 404. The page names that case and offers no Retry.
 */
class BookNotInCatalogueTest {

    @Test fun theServers404SaysTheBookLeftTheCatalogue() {
        val error = bookLoadError(ApiResult.Failure(ErrorCodes.NOT_FOUND, "Libro non trovato.", 404, fromEnvelope = true))
        assertEquals(ErrorCodes.NOT_FOUND, error.code)
        assertEquals(R.string.book_not_in_catalogue, error.messageRes)
        assertEquals("the local wording, not the server's generic one", "", error.message)
    }

    @Test fun a404WithoutTheServerEnvelopeIsTheSameCase() {
        val error = bookLoadError(ApiResult.Failure(ErrorCodes.UNKNOWN, "", 404))
        assertEquals(ErrorCodes.NOT_FOUND, error.code)
        assertEquals(R.string.book_not_in_catalogue, error.messageRes)
    }

    @Test fun anyOtherFailureKeepsTheServerMessageAndRetry() {
        val error = bookLoadError(ApiResult.Failure(ErrorCodes.SERVER_ERROR, "Errore interno.", 500))
        assertEquals(ErrorCodes.SERVER_ERROR, error.code)
        assertEquals("Errore interno.", error.message)
        assertEquals(R.string.book_error_load, error.messageRes)
    }
}
