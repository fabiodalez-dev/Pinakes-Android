package com.pinakes.app

import com.pinakes.app.data.local.*
import com.pinakes.app.data.model.*
import com.pinakes.app.data.staff.*
import com.pinakes.app.ui.screens.staff.scan.ScanPhase
import com.pinakes.app.ui.screens.staff.scan.StaffScanUiState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class SharedIsbnTest {
    private val code = "9780306406157"
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun lookupShowsVolumesEvenWhenTheFirstBookOwnsTheCode() {
        val lookup = json.decodeFromString<IsbnLookup>("""{"existing":{"id":1},"set":{"isbn_set":"$code","volumes":[{"id":2,"title":"Two","series_number":"II"}]}}""")
        val books = requireNotNull(lookup.volumeSet)
        assertEquals("II", books.volumes.single().number)
        val phase = ScanPhase.Volumes(requireNotNull(IsbnCodec.fromManual(code)), books)
        assertTrue(StaffScanUiState(phase = phase, autoConfirm = true).sheetOpen)
        assertNull(json.decodeFromString<IsbnLookup>("{}").volumeSet)
    }

    @Test fun offerClearsOnlyConflictingIdentifiersAndKeepsTheDraft() {
        val meta = json.decodeFromString<Meta>("""{"existing":null,"by_set":true,"set_volume":{"id":3,"title":"Third"},"set_offer":{"isbn_set":"$code","clear":["isbn13","isbn10"]}}""")
        assertTrue(meta.bySet)
        assertEquals(3, meta.setVolume?.id)
        val form = StaffBookForm(title = "Fourth", isbn13 = code, isbn10 = "0306406152", ean = "4006381333931")
        val body = StaffBookWrite.create(form.asVolume(requireNotNull(meta.setOffer)))
        assertEquals(code, body["isbn_set"]?.jsonPrimitive?.content)
        assertEquals("Fourth", body["title"]?.jsonPrimitive?.content)
        assertEquals(form.ean, body["ean"]?.jsonPrimitive?.content)
        assertFalse("isbn13" in body || "isbn10" in body)
        assertFalse("isbn_set" in StaffBookWrite.create(form))
        assertTrue(FormField.ISBN_SET in form.copy(isbnSet = "bad").validate())
    }

    @Test fun updatePreservesOmittedFieldsAndAllowsExplicitRemoval() {
        val original = json.decodeFromString<StaffBook>("""{"id":7,"title":"Book","isbn_set":"$code"}""")
        val form = StaffBookForm.from(original)
        assertEquals(code, form.isbnSet)
        assertFalse("isbn_set" in StaffBookWrite.update(original, form.copy(title = "Changed")))
        assertEquals("", StaffBookWrite.update(original, form.copy(isbnSet = ""))["isbn_set"]?.jsonPrimitive?.content)
    }

    @Test fun syncAndSummaryPreserveSetAndIndexBothIsbnForms() {
        val row = json.decodeFromString<SyncBook>("""{"id":7,"isbn_set":"$code"}""").toCached()
        assertTrue(row.searchKey.contains(SearchText.queryPattern("0-306-40615-2")))
        assertTrue(row.searchKey.contains(code))
        assertEquals(code, row.toSummary().toCached().toOfflineDetail().isbnSet)
        assertNull(row.toOfflineDetail().isbn13)
        assertTrue(SyncBook(isbnSet = "0036000291452").toCached().searchKey.contains("036000291452"))
    }

    @Test fun optionalStaffResultsRemainCompatible() {
        assertFalse(json.decodeFromString<StaffLookups>("{}").supportsIsbnSet)
        assertTrue(json.decodeFromString<StaffLookups>("""{"supports_isbn_set":true}""").supportsIsbnSet)
        assertNull(json.decodeFromString<SyncResult>("{}").nextAfter)
        assertEquals(45, json.decodeFromString<SyncResult>("""{"next_after":45}""").nextAfter)
        assertTrue(json.decodeFromString<ParentWorkResult>("{}").renumbered.isEmpty())
        val result = json.decodeFromString<ParentWorkResult>("""{"renumbered":[{"book_id":2,"series_number":"II","volume_number":2}]}""")
        assertEquals(2, result.renumbered.single().volumeNumber)
    }

    @Test fun volumeKeepsMetadataWithoutCopyingTheSetsIdentifiers() {
        val preview = json.decodeFromString<IsbnPreview>("""{"title":"Opera","authors":["Ada"],"publisher":"P","language":"it","isbn13":"$code","ean":"$code"}""")
        val id = requireNotNull(IsbnCodec.fromManual(code))
        val form = StaffBookForm.fromPreview(preview, id, code)
        assertEquals("Ada", form.authors.single().name)
        assertEquals("P", form.publishers.single().name)
        assertEquals("it", form.language)
        assertEquals(code, form.isbnSet)
        assertTrue(listOf(form.isbn10, form.isbn13, form.ean).all { it.isEmpty() })
        assertEquals(code, StaffBookForm.fromPreview(null, id, code).isbnSet)
        assertEquals(code, StaffBookForm.fromPreview(preview, id).isbn13)
    }

    @Test fun conflictDuringSaveOffersVolumesInsteadOfAnUnrelatedCopy() {
        val id = requireNotNull(IsbnCodec.fromManual(code))
        val meta = Meta(bySet = true, setVolume = SetVolume(3, "Three"))
        val phase = ScanPhase.conflict(id, meta, ExistingBook(id = 9)) as ScanPhase.Volumes
        assertEquals(3, phase.books.volumes.single().id)
        assertEquals(code, phase.books.code)
        assertTrue(ScanPhase.conflict(id, null, ExistingBook(id = 9)) is ScanPhase.Duplicate)
    }
}
