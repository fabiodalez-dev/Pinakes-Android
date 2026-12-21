package com.pinakes.app

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.pinakes.app.data.model.Envelope
import com.pinakes.app.data.model.HealthPayload
import com.pinakes.app.data.model.RegisterResult
import com.pinakes.app.data.model.StaffBookFilters
import com.pinakes.app.data.model.StaffBookRow
import com.pinakes.app.data.network.StaffApi
import com.pinakes.app.data.store.InstanceFeatures
import com.pinakes.app.ui.screens.staff.StaffBooksViewModel
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit

/**
 * Pinakes 0.9.8's book list filters in the staff area (Mobile API 1.13.0) and the
 * registration answer of Pinakes 0.9.7: which filters a server allows, what reaches
 * the API, and how older servers keep the previous behaviour.
 */
class StaffBookFiltersTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; coerceInputValues = true }
    private lateinit var server: MockWebServer
    private lateinit var api: StaffApi

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        api = Retrofit.Builder()
            .baseUrl(server.url("/api/v1/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(StaffApi::class.java)
    }

    @After fun tearDown() = server.shutdown()

    private fun features(extra: String, appAccess: Boolean = true) = InstanceFeatures.from(
        json.decodeFromString<HealthPayload>(
            """{"name":"Lib","app_access_enabled":$appAccess,"features":{"catalog":true,"staff_catalog":true$extra}}""",
        ),
    )

    // ── which filters the sheet offers ───────────────────────────────────

    @Test fun anOlderServerOffersOnlyAvailability() {
        val s = StaffBooksViewModel.initialState(features(""","desiderata":true"""))
        assertFalse(s.canFilterStatus)
        assertFalse(s.canFilterWanted)
        assertFalse(s.canFilterSupplier)
    }

    @Test fun aServerWithTheFiltersOffersStatusAndWantedWithDesiderataOn() {
        val s = StaffBooksViewModel.initialState(features(""","staff_book_filters":true,"desiderata":true"""))
        assertTrue(s.canFilterStatus)
        assertTrue(s.canFilterWanted)
    }

    @Test fun theWantedFilterNeedsTheDesiderataPluginAsOnTheWeb() {
        val s = StaffBooksViewModel.initialState(features(""","staff_book_filters":true,"desiderata":false"""))
        assertTrue(s.canFilterStatus)
        assertFalse(s.canFilterWanted)
    }

    @Test fun theSupplierFilterNeedsTheModuleAndItsArea() {
        assertTrue(StaffBooksViewModel.initialState(features(""","suppliers":true,"staff_suppliers":true""")).canFilterSupplier)
        assertFalse(StaffBooksViewModel.initialState(features(""","suppliers":true""")).canFilterSupplier)
        assertFalse(StaffBooksViewModel.initialState(features(""","staff_suppliers":true""")).canFilterSupplier)
    }

    @Test fun appAccessOffHidesEveryServerFilter() {
        val s = StaffBooksViewModel.initialState(
            features(""","staff_book_filters":true,"desiderata":true,"suppliers":true,"staff_suppliers":true""", appAccess = false),
        )
        assertFalse(s.canFilterStatus)
        assertFalse(s.canFilterWanted)
        assertFalse(s.canFilterSupplier)
    }

    @Test fun theActiveCountMatchesTheChosenFilters() {
        assertEquals(0, StaffBookFilters().active)
        assertEquals(1, StaffBookFilters(available = true).active)
        assertEquals(4, StaffBookFilters(status = "perso", wanted = StaffBookFilters.WANTED, available = true, supplierId = 3).active)
    }

    @Test fun theStatusesAreTheOnesTheWebListOffers() {
        assertEquals(
            listOf("disponibile", "prestato", "prenotato", "non_disponibile", "danneggiato", "perso"),
            StaffBookFilters.STATUSES,
        )
    }

    // ── what reaches the API ─────────────────────────────────────────────

    private fun enqueueRows(body: String = """{"data":[],"meta":{}}""") =
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(body))

    @Test fun noFilterSendsNoFilterKey() = runTest {
        enqueueRows()
        api.books(q = "calvino")
        val url = server.takeRequest().requestUrl!!
        assertEquals("calvino", url.queryParameter("q"))
        listOf("available", "supplier_id", "status", "wanted").forEach { assertNull(it, url.queryParameter(it)) }
    }

    @Test fun everyFilterTravelsUnderTheServersKey() = runTest {
        enqueueRows()
        api.books(available = "1", supplierId = 7, status = "prenotato", wanted = StaffBookFilters.CATALOGUE)
        val url = server.takeRequest().requestUrl!!
        assertEquals("1", url.queryParameter("available"))
        assertEquals("7", url.queryParameter("supplier_id"))
        assertEquals("prenotato", url.queryParameter("status"))
        assertEquals("catalogue", url.queryParameter("wanted"))
    }

    // ── rows and the registration answer ─────────────────────────────────

    @Test fun aRowCarriesTheStoredStatusAndAnOlderRowHasNone() {
        val rows = json.decodeFromString<Envelope<List<StaffBookRow>>>(
            """{"data":[{"id":1,"title":"A","status":"perso","is_wanted":false},{"id":2,"title":"B"}]}""",
        ).data!!
        assertEquals("perso", rows[0].status)
        assertNull(rows[1].status)
    }

    @Test fun theRegistrationAnswerSaysWhetherApprovalIsNeeded() {
        val now = json.decodeFromString<Envelope<RegisterResult>>(
            """{"data":{"email_verification":true,"requires_approval":false},"meta":{"message":"ok"}}""",
        ).data!!
        assertEquals(false, now.requiresApproval)
        // Before 0.9.7 the data carried only a message: the app keeps its approval wording.
        val before = json.decodeFromString<Envelope<RegisterResult>>("""{"data":{"message":"ok"}}""").data!!
        assertNull(before.requiresApproval)
    }
}
