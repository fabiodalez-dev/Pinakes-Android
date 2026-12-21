package com.pinakes.app.ui.screens.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pinakes.app.R
import com.pinakes.app.data.model.StaffBookFilters
import com.pinakes.app.ui.components.PrimaryButton
import com.pinakes.app.ui.theme.Spacing

/** Localized label of a stored book state (`libri.stato`), or null for an unknown value. */
internal fun staffBookStatusLabelRes(status: String?): Int? = when (status) {
    "disponibile" -> R.string.staff_book_status_disponibile
    "prestato" -> R.string.staff_book_status_prestato
    "prenotato" -> R.string.staff_book_status_prenotato
    "non_disponibile" -> R.string.staff_book_status_non_disponibile
    "danneggiato" -> R.string.staff_book_status_danneggiato
    "perso" -> R.string.staff_book_status_perso
    else -> null
}

/**
 * The staff book list's filters, as the web book list has them: availability, the wanted
 * switch (Desiderata on), the stored status and the supplier. Each section shows only when
 * the server and its modules allow it. Edits stay in the sheet until "Apply".
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StaffBookFilterSheet(
    state: StaffBooksUiState,
    onApply: (StaffBookFilters) -> Unit,
    onRetrySuppliers: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(Unit) { onRetrySuppliers() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.background) {
        StaffBookFilterContent(state, onApply, onRetrySuppliers)
    }
}

/** The sheet's body, apart so it can be drawn and checked outside a popup window. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun StaffBookFilterContent(
    state: StaffBooksUiState,
    onApply: (StaffBookFilters) -> Unit,
    onRetrySuppliers: () -> Unit,
) {
    var draft by remember { mutableStateOf(state.filters) }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.lg)
            .navigationBarsPadding()
            .testTag("staff-book-filters"),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.filters_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (draft.active > 0) {
                TextButton(onClick = { draft = StaffBookFilters() }) { Text(stringResource(R.string.filters_clear)) }
            }
        }
        Spacer(Modifier.height(Spacing.md))

        val chipColors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
        val check: @Composable () -> Unit = { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.height(18.dp)) }

        // Availability: every server reads `available`.
        SheetSection(stringResource(R.string.filters_section_availability))
        FilterChip(
            selected = draft.available,
            onClick = { draft = draft.copy(available = !draft.available) },
            label = { Text(stringResource(R.string.filters_available_now)) },
            leadingIcon = if (draft.available) check else null,
            colors = chipColors,
        )

        if (state.canFilterWanted) {
            Spacer(Modifier.height(28.dp))
            SheetSection(stringResource(R.string.staff_books_filter_wanted))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                listOf(
                    null to R.string.staff_books_filter_all,
                    StaffBookFilters.CATALOGUE to R.string.staff_books_filter_catalogue_only,
                    StaffBookFilters.WANTED to R.string.staff_books_filter_wanted_only,
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = draft.wanted == value,
                        onClick = { draft = draft.copy(wanted = value) },
                        label = { Text(stringResource(label)) },
                        colors = chipColors,
                        modifier = Modifier.testTag("wanted-${value ?: "all"}"),
                    )
                }
            }
        }

        if (state.canFilterStatus) {
            Spacer(Modifier.height(28.dp))
            SheetSection(stringResource(R.string.staff_books_filter_status))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(
                    selected = draft.status == null,
                    onClick = { draft = draft.copy(status = null) },
                    label = { Text(stringResource(R.string.staff_books_filter_all)) },
                    colors = chipColors,
                )
                StaffBookFilters.STATUSES.forEach { value ->
                    FilterChip(
                        selected = draft.status == value,
                        onClick = { draft = draft.copy(status = if (draft.status == value) null else value) },
                        label = { Text(stringResource(staffBookStatusLabelRes(value) ?: R.string.staff_books_filter_all)) },
                        colors = chipColors,
                        modifier = Modifier.testTag("status-$value"),
                    )
                }
            }
        }

        if (state.canFilterSupplier) {
            Spacer(Modifier.height(28.dp))
            SheetSection(stringResource(R.string.staff_books_filter_supplier))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(
                    selected = draft.supplierId == null,
                    onClick = { draft = draft.copy(supplierId = null, supplierName = null) },
                    label = { Text(stringResource(R.string.staff_books_filter_supplier_all)) },
                    colors = chipColors,
                )
                // A supplier chosen earlier stays visible even if the list failed to load.
                val suppliers = state.suppliers.orEmpty()
                val chosenMissing = draft.supplierId != null && suppliers.none { it.id == draft.supplierId }
                if (chosenMissing) {
                    FilterChip(selected = true, onClick = {}, label = { Text(draft.supplierName ?: "#${draft.supplierId}") }, colors = chipColors)
                }
                suppliers.forEach { s ->
                    FilterChip(
                        selected = draft.supplierId == s.id,
                        onClick = {
                            draft = if (draft.supplierId == s.id) draft.copy(supplierId = null, supplierName = null)
                            else draft.copy(supplierId = s.id, supplierName = s.name)
                        },
                        label = { Text(s.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = chipColors,
                    )
                }
            }
            if (state.suppliersError) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.staff_books_filter_supplier_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetrySuppliers) { Text(stringResource(R.string.action_retry)) }
                }
            }
        }

        Spacer(Modifier.height(Spacing.xl))
        PrimaryButton(
            label = if (draft.active > 0) stringResource(R.string.filters_apply_count, draft.active)
            else stringResource(R.string.filters_apply),
            onClick = { onApply(draft) },
            modifier = Modifier.fillMaxWidth().testTag("staff-book-filters-apply"),
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SheetSection(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = Spacing.sm),
    )
}
