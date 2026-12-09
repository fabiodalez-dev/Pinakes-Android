package com.pinakes.app.ui.screens.library

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pinakes.app.R
import com.pinakes.app.data.model.LoanItem
import com.pinakes.app.data.model.ReservationItem
import com.pinakes.app.ui.common.DateFormat
import com.pinakes.app.ui.common.StatusMapping
import com.pinakes.app.data.network.ErrorCodes
import androidx.compose.material.icons.outlined.CloudOff
import com.pinakes.app.ui.common.UiState
import com.pinakes.app.ui.common.resolvedMessage
import com.pinakes.app.ui.components.ConfirmDialog
import com.pinakes.app.ui.components.EmptyState
import com.pinakes.app.ui.components.ErrorState
import com.pinakes.app.ui.components.InlineErrorBanner
import com.pinakes.app.ui.components.LoadingState
import com.pinakes.app.ui.components.MediaRow
import com.pinakes.app.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(onBookClick: (Int) -> Unit) {
    val vm: LibraryViewModel = hiltViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var confirmCancel by remember { mutableStateOf<CancelTarget?>(null) }

    val snackbarHost = remember { androidx.compose.material3.SnackbarHostState() }
    val snackbarMessage = state.snackbar ?: state.snackbarRes?.let { stringResource(it) }
    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { snackbarHost.showSnackbar(it); vm.consumeSnackbar() }
    }

    androidx.compose.material3.Scaffold(
        snackbarHost = { androidx.compose.material3.SnackbarHost(snackbarHost) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val tabs = listOf(
                stringResource(R.string.library_tab_active),
                stringResource(R.string.library_tab_history),
                stringResource(R.string.library_tab_reservations),
            )
            // Scrollable so a long label ("Reservations", "Vormerkungen") never wraps mid-word at
            // phone widths.
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 0.dp, containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEachIndexed { i, label ->
                    Tab(
                        selected = tab == i,
                        onClick = { tab = i },
                        text = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false) },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = vm::refresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when (val content = state.content) {
                    is UiState.Loading -> LoadingState(label = stringResource(R.string.library_loading))
                    is UiState.Error -> if (content.code == ErrorCodes.NETWORK) {
                        EmptyState(
                            title = stringResource(R.string.offline_no_copy_title),
                            subtitle = stringResource(R.string.offline_no_copy),
                            icon = Icons.Outlined.CloudOff,
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = vm::refresh,
                        )
                    } else {
                        ErrorState(message = content.resolvedMessage(), onRetry = vm::refresh)
                    }
                    is UiState.Success -> Column(Modifier.fillMaxSize()) {
                        val data = content.data
                        if (state.offline || !state.connected) {
                            InlineErrorBanner(
                                message = stringResource(R.string.offline_lists_cached),
                                onRetry = vm::refresh,
                                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                            )
                        }
                        when (tab) {
                            0 -> ActiveLoanList(
                                loans = data.loans.active + data.loans.pending,
                                emptyTitle = stringResource(R.string.library_empty_active_title),
                                emptySubtitle = stringResource(R.string.library_empty_active_subtitle),
                                cancelingId = state.cancelingId,
                                onBookClick = onBookClick,
                                onCancel = { confirmCancel = CancelTarget(it, isLoan = true) },
                                actionsEnabled = state.showActions,
                            )
                            1 -> LoanList(
                                loans = data.loans.history,
                                emptyTitle = stringResource(R.string.library_empty_history_title),
                                emptySubtitle = stringResource(R.string.library_empty_history_subtitle),
                                onBookClick = onBookClick,
                            )
                            else -> ReservationList(
                                reservations = data.reservations,
                                cancelingId = state.cancelingId,
                                onBookClick = onBookClick,
                                onCancel = { confirmCancel = CancelTarget(it, isLoan = false) },
                                actionsEnabled = state.showActions,
                            )
                        }
                    }
                }
            }
        }
    }

    confirmCancel?.let { target ->
        ConfirmDialog(
            title = stringResource(if (target.isLoan) R.string.library_confirm_cancel_loan_title else R.string.library_confirm_cancel_title),
            body = stringResource(if (target.isLoan) R.string.library_confirm_cancel_loan_body else R.string.library_confirm_cancel_body),
            confirmLabel = stringResource(R.string.library_confirm_cancel_confirm),
            dismissLabel = stringResource(R.string.library_confirm_cancel_keep),
            onConfirm = {
                if (target.isLoan) vm.cancelLoan(target.id) else vm.cancelReservation(target.id)
                confirmCancel = null
            },
            onDismiss = { confirmCancel = null },
        )
    }
}

private data class CancelTarget(val id: Int, val isLoan: Boolean)

/**
 * "Active" tab: shows the user's current loan situation in urgency order with small section
 * headers — OVERDUE (red) first, then ON LOAN (with due date), then READY/SCHEDULED, then
 * PENDING requests. Each row carries a clear due-date line and the localized status chip.
 */
@Composable
private fun ActiveLoanList(
    loans: List<LoanItem>,
    emptyTitle: String,
    emptySubtitle: String,
    cancelingId: Int?,
    onBookClick: (Int) -> Unit,
    onCancel: (Int) -> Unit,
    actionsEnabled: Boolean = true,
) {
    if (loans.isEmpty()) {
        EmptyState(title = emptyTitle, subtitle = emptySubtitle, icon = Icons.AutoMirrored.Outlined.LibraryBooks)
        return
    }
    // Group by urgency bucket, preserving the bucket order (Overdue → … → Pending).
    val grouped = loans
        .groupBy { StatusMapping.loanGroup(it) }
        .toSortedMap(compareBy { it.order })

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        grouped.forEach { (group, groupLoans) ->
            val headerRes = when (group) {
                StatusMapping.LoanGroup.Overdue -> R.string.library_section_overdue
                StatusMapping.LoanGroup.OnLoan -> R.string.library_section_on_loan
                StatusMapping.LoanGroup.ReadyScheduled -> R.string.library_section_upcoming
                StatusMapping.LoanGroup.Pending -> R.string.library_section_pending
            }
            val isOverdue = group == StatusMapping.LoanGroup.Overdue
            item(key = "header_${group.name}") {
                Text(
                    text = stringResource(headerRes),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isOverdue) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.xs),
                )
            }
            items(groupLoans, key = { it.id }) { loan ->
                LoanRow(
                    loan = loan,
                    cancelingId = cancelingId,
                    onBookClick = onBookClick,
                    onCancel = if (actionsEnabled) onCancel else null,
                )
            }
        }
    }
}

@Composable
private fun LoanList(
    loans: List<LoanItem>,
    emptyTitle: String,
    emptySubtitle: String,
    onBookClick: (Int) -> Unit,
) {
    if (loans.isEmpty()) {
        EmptyState(title = emptyTitle, subtitle = emptySubtitle, icon = Icons.AutoMirrored.Outlined.LibraryBooks)
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(loans, key = { it.id }) { loan ->
            LoanRow(loan = loan, onBookClick = onBookClick)
        }
    }
}

/**
 * A single loan row. The metadata line is the clearest signal of the loan's timing:
 * an overdue loan shows "Overdue" in red; an active loan shows "Due <date>"; a returned
 * loan shows "Returned <date>"; otherwise the borrow date. The status chip carries the
 * localized, colour-coded state.
 */
@Composable
private fun androidx.compose.foundation.lazy.LazyItemScope.LoanRow(
    loan: LoanItem,
    cancelingId: Int? = null,
    onBookClick: (Int) -> Unit,
    onCancel: ((Int) -> Unit)? = null,
) {
    val (status, statusLabel) = StatusMapping.loan(loan)
    val label = statusLabel.resId?.let { stringResource(it) } ?: statusLabel.fallback
    val attention = StatusMapping.loanNeedsAttention(loan)
    val dateLine = when (val date = StatusMapping.loanDate(loan)) {
        null -> null
        else -> when (date.kind) {
            StatusMapping.LoanDateKind.Overdue -> date.value?.let {
                stringResource(R.string.library_overdue_since, DateFormat.date(it))
            } ?: stringResource(R.string.library_overdue_label)
            StatusMapping.LoanDateKind.Returned ->
                stringResource(R.string.library_returned_on, DateFormat.date(requireNotNull(date.value)))
            StatusMapping.LoanDateKind.Requested ->
                stringResource(R.string.library_requested_on, DateFormat.date(requireNotNull(date.value)))
            StatusMapping.LoanDateKind.Pickup ->
                stringResource(R.string.library_pickup_by, DateFormat.date(requireNotNull(date.value)))
            StatusMapping.LoanDateKind.Due ->
                stringResource(R.string.library_due_label, DateFormat.date(requireNotNull(date.value)))
            StatusMapping.LoanDateKind.Borrowed ->
                stringResource(R.string.library_borrowed_on, DateFormat.date(requireNotNull(date.value)))
        }
    }
    val bookRemoved = StatusMapping.isBookRemoved(loan)
    MediaRow(
        modifier = Modifier.animateItem(),
        title = if (bookRemoved) stringResource(R.string.library_book_removed) else loan.title,
        coverUrl = loan.coverUrl,
        line1 = dateLine,
        line1Color = if (attention) MaterialTheme.colorScheme.error else null,
        status = status,
        statusLabel = label,
        onClick = if (bookRemoved) null else ({ onBookClick(loan.bookId) }),
        trailing = if (loan.cancellable && onCancel != null) {
            {
                TextButton(
                    onClick = { onCancel(loan.id) },
                    enabled = cancelingId != loan.id,
                ) { Text(stringResource(R.string.library_cancel)) }
            }
        } else null,
    )
}

@Composable
private fun ReservationList(
    reservations: List<ReservationItem>,
    cancelingId: Int?,
    onBookClick: (Int) -> Unit,
    onCancel: (Int) -> Unit,
    actionsEnabled: Boolean = true,
) {
    if (reservations.isEmpty()) {
        EmptyState(
            title = stringResource(R.string.library_empty_reservations_title),
            subtitle = stringResource(R.string.library_empty_reservations_subtitle),
            icon = Icons.AutoMirrored.Outlined.LibraryBooks,
        )
        return
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        items(reservations, key = { it.id }) { r ->
            val (status, statusLabel) = StatusMapping.reservation(r.status)
            val label = statusLabel.resId?.let { stringResource(it) } ?: statusLabel.fallback
            val queueText = r.queuePosition?.let { stringResource(R.string.library_queue_position, it) }
            val line = buildString {
                if (r.requestedFrom != null) append(DateFormat.date(r.requestedFrom))
                if (r.requestedTo != null) append(" – ${DateFormat.date(r.requestedTo)}")
                if (queueText != null) {
                    if (isNotEmpty()) append(" · ")
                    append(queueText)
                }
            }.ifBlank { null }
            MediaRow(
                modifier = Modifier.animateItem(),
                title = r.title,
                coverUrl = r.coverUrl,
                line1 = line,
                status = status,
                statusLabel = label,
                onClick = { onBookClick(r.bookId) },
                trailing = if (actionsEnabled && StatusMapping.isReservationCancellable(r.status)) {
                    {
                        TextButton(
                            onClick = { onCancel(r.id) },
                            enabled = cancelingId != r.id,
                        ) { Text(stringResource(R.string.library_cancel)) }
                    }
                } else null,
            )
        }
    }
}
