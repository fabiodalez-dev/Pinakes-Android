package com.pinakes.app

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.pinakes.app.data.model.StaffBookFilters
import com.pinakes.app.data.model.Supplier
import com.pinakes.app.ui.screens.staff.StaffBookFilterContent
import com.pinakes.app.ui.screens.staff.StaffBookFilterSheet
import com.pinakes.app.ui.screens.staff.StaffBooksUiState
import com.pinakes.app.ui.theme.PinakesTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The staff book list's filter sheet: sections follow the server, Apply hands back the draft. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StaffBookFilterSheetTest {
    private val compose = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(object : TestWatcher() {
        override fun starting(description: Description) {
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }).around(compose)

    private var applied: StaffBookFilters? = null
    private var supplierLoads = 0

    /** The body in the main window (drawable); the sheet itself is checked once below. */
    private fun show(state: StaffBooksUiState) {
        compose.setContent {
            PinakesTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(androidx.compose.material3.MaterialTheme.colorScheme.background)) {
                    StaffBookFilterContent(state = state, onApply = { applied = it }, onRetrySuppliers = { supplierLoads++ })
                }
            }
        }
        compose.waitForIdle()
    }

    private fun text(id: Int) = app.getString(id)

    /** Saves what the sheet draws when PINAKES_SCREENSHOT_DIR is set (review aid, never fails a test). */
    private fun snapshot(name: String) {
        val dir = System.getenv("PINAKES_SCREENSHOT_DIR") ?: return
        runCatching {
            compose.waitForIdle()
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            File(dir).mkdirs()
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }.onFailure { println("snapshot $name skipped: $it") }
    }

    @Test fun anOlderServerShowsOnlyAvailability() {
        show(StaffBooksUiState(loading = false))
        compose.onNodeWithText(text(R.string.filters_available_now)).assertExists()
        compose.onAllNodesWithText(text(R.string.staff_books_filter_status)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.staff_books_filter_wanted)).assertCountEquals(0)
        compose.onAllNodesWithText(text(R.string.staff_books_filter_supplier)).assertCountEquals(0)
        snapshot("filters-older-server")
    }

    @Test fun everySectionTheServerAllowsAndApplyHandsBackTheChoice() {
        show(
            StaffBooksUiState(
                loading = false, canFilterStatus = true, canFilterWanted = true, canFilterSupplier = true,
                suppliers = listOf(Supplier(id = 4, name = "Libreria Nord"), Supplier(id = 9, name = "Editrice Sud")),
            ),
        )
        snapshot("filters-all-sections")
        compose.onNodeWithText(text(R.string.filters_available_now)).performClick()
        compose.onNodeWithTag("wanted-wanted").performScrollTo().performClick()
        compose.onNodeWithTag("status-prenotato").performScrollTo().performClick()
        compose.onNodeWithText("Editrice Sud").performScrollTo().performClick()
        compose.onNodeWithText(app.getString(R.string.filters_apply_count, 4)).performScrollTo().assertExists()
        snapshot("filters-chosen")
        compose.onNodeWithTag("staff-book-filters-apply").performScrollTo().performClick()
        assertEquals(
            StaffBookFilters(status = "prenotato", wanted = StaffBookFilters.WANTED, available = true, supplierId = 9, supplierName = "Editrice Sud"),
            applied,
        )
    }

    @Test fun theSheetLoadsTheSuppliersWhenItOpens() {
        compose.setContent {
            PinakesTheme {
                StaffBookFilterSheet(StaffBooksUiState(loading = false, canFilterSupplier = true), { applied = it }, { supplierLoads++ }, {})
            }
        }
        compose.waitForIdle()
        assertEquals(1, supplierLoads)
        compose.onNodeWithTag("staff-book-filters").assertExists()
    }

    @Test fun tappingTheChosenStatusAgainRemovesIt() {
        show(StaffBooksUiState(loading = false, canFilterStatus = true, filters = StaffBookFilters(status = "perso")))
        compose.onNodeWithTag("status-perso").performScrollTo().performClick()
        compose.onNodeWithTag("staff-book-filters-apply").performScrollTo().performClick()
        assertNull(applied?.status)
    }

    @Test fun clearEmptiesTheDraftBeforeApply() {
        show(StaffBooksUiState(loading = false, canFilterStatus = true, filters = StaffBookFilters(status = "perso", available = true)))
        compose.onNodeWithText(text(R.string.filters_clear)).performClick()
        compose.onNodeWithTag("staff-book-filters-apply").performScrollTo().performClick()
        assertEquals(StaffBookFilters(), applied)
    }

    @Test fun aSupplierListThatFailedOffersRetry() {
        show(StaffBooksUiState(loading = false, canFilterSupplier = true, suppliers = emptyList(), suppliersError = true))
        compose.onNodeWithText(text(R.string.staff_books_filter_supplier_error)).performScrollTo().assertExists()
        compose.onNodeWithText(text(R.string.action_retry)).performScrollTo().performClick()
        assertEquals(1, supplierLoads)
    }
}
