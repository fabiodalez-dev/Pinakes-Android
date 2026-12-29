package com.pinakes.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------- Envelope ----------
@Serializable
data class Envelope<T>(
    val data: T? = null,
    val meta: Meta? = null,
    val error: ApiError? = null,
)

@Serializable
data class Meta(
    @SerialName("next_cursor") val nextCursor: String? = null,
    @SerialName("total_count") val totalCount: Int? = null,
    val https: Boolean? = null,
    val warning: String? = null, // "insecure_transport" on /health
    // Set by endpoints that cap their result set (periodicals year issues: 400 max) to say
    // the list was cut short. Nullable with a null default on purpose: servers older than
    // the field simply omit it, and absent must read as "not truncated", never as "true".
    val truncated: Boolean? = null,
    // Keyset pagination extras (staff list, catalogue sync). Absent on older endpoints.
    val count: Int? = null,
    val limit: Int? = null,
    @SerialName("has_more") val hasMore: Boolean? = null,
    // Error context: 409 `duplicate` carries the existing record, 409 `conflict` a reason
    // (e.g. `active_circulation`). Kept as raw JSON so each caller decodes its own shape.
    val existing: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("set_offer") val setOffer: SetOffer? = null,
    @SerialName("set_volume") val setVolume: SetVolume? = null,
    @SerialName("by_set") val bySet: Boolean = false,
    val reason: String? = null,
    // Mobile API 1.7.0 error/result context: the offending field of a 422, the next expected
    // chunk start of a 409 `out_of_order`, a rename that merged into an existing series, a
    // server message accompanying a successful action, the seconds of a 429.
    val field: String? = null,
    val processed: Int? = null,
    val merged: Boolean? = null,
    val message: String? = null,
    @SerialName("retry_after") val retryAfter: Int? = null,
    // A create replayed through its Idempotency-Key: the original resource, nothing new made.
    val replayed: Boolean? = null,
    // 409 `merge_error` on an author/publisher merge: ids that no longer exist (already merged).
    val missing: List<Int>? = null,
    // 409 `not_available` on POST /reservations (Mobile API 1.8.2): when the start day is free
    // but a scheduled loan or reservation begins inside the requested window, the longest loan
    // still possible, so the app can propose that return date. Absent otherwise and on older servers.
    @SerialName("max_end_date") val maxEndDate: String? = null,
    @SerialName("max_duration_days") val maxDurationDays: Int? = null,
    @SerialName("first_conflict_date") val firstConflictDate: String? = null,
)

@Serializable
data class ApiError(
    val code: String = "unknown",   // invalid_credentials | app_disabled | rate_limited | ...
    val message: String = "",
)

// ---------- Health / discovery ----------
@Serializable
data class HealthPayload(
    val name: String = "Pinakes",
    val logo: String? = null,
    val version: String = "",
    @SerialName("api_version") val apiVersion: String = "v1",
    val features: HealthFeatures = HealthFeatures(),
    // When true the instance is a read-only browsable catalog: loans, reservations and
    // wishlist are disabled (and the matching booleans in [features] are false).
    @SerialName("catalogue_mode") val catalogueMode: Boolean = false,
    // Server-authoritative approval mode (Mobile API since Pinakes 0.7.46).
    @SerialName("loan_approval_required") val loanApprovalRequired: Boolean = true,
    @SerialName("app_access_enabled") val appAccessEnabled: Boolean = false,
    @SerialName("registration_enabled") val registrationEnabled: Boolean = false,
    @SerialName("private_mode") val privateMode: Boolean = false,
    @SerialName("vapid_public_key") val vapidPublicKey: String? = null,
    /** Registration settings mirror (server 0.8.5+); absent on older servers. */
    val registration: HealthRegistration? = null,
)

/** `data.registration` of `/health`: which optional profile fields the library shows. */
@Serializable
data class HealthRegistration(
    @SerialName("show_sesso") val showSesso: Boolean? = null,
    @SerialName("show_cod_fiscale") val showCodFiscale: Boolean? = null,
)

@Serializable
data class HealthFeatures(
    val catalog: Boolean = false,
    val loans: Boolean = false,
    val reservations: Boolean = false,
    val wishlist: Boolean = false,
    val messages: Boolean = false,
    val notifications: Boolean = false,
    val push: Boolean = false,
    // Star + text book reviews (a borrower can review a title; everyone reads them).
    val reviews: Boolean = false,
    val archives: Boolean = false,
    val desiderata: Boolean = false,
    // Mobile API 1.6.0: staff content management, delta catalogue sync and the personal
    // loans calendar feed. Older servers omit them, so they default to off.
    @SerialName("staff_catalog") val staffCatalog: Boolean = false,
    @SerialName("catalog_sync") val catalogSync: Boolean = false,
    @SerialName("calendar_feed") val calendarFeed: Boolean = false,
    // Mobile API 1.7.0 staff areas. Each is a server decision (plugin active, catalogue mode
    // off, legacy schema); older servers omit them, so every area stays hidden by default.
    @SerialName("staff_circulation") val staffCirculation: Boolean = false,
    @SerialName("staff_copies") val staffCopies: Boolean = false,
    @SerialName("staff_series") val staffSeries: Boolean = false,
    @SerialName("staff_merges") val staffMerges: Boolean = false,
    @SerialName("staff_labels") val staffLabels: Boolean = false,
    @SerialName("staff_imports") val staffImports: Boolean = false,
    @SerialName("staff_covers") val staffCovers: Boolean = false,
    @SerialName("staff_desiderata") val staffDesiderata: Boolean = false,
    @SerialName("staff_archives") val staffArchives: Boolean = false,
    @SerialName("staff_periodicals") val staffPeriodicals: Boolean = false,
    @SerialName("staff_bookclub") val staffBookClub: Boolean = false,
    @SerialName("staff_frbr") val staffFrbr: Boolean = false,
    @SerialName("staff_digital_library") val staffDigitalLibrary: Boolean = false,
    @SerialName("staff_librarything") val staffLibraryThing: Boolean = false,
    // Pinakes 0.9.0 feature toggles (Mobile API 1.9.1), each already false in catalogue mode.
    // Older servers omit them: no fines ledger, no closures calendar, no patron-type rules.
    val fines: Boolean = false,
    @SerialName("closures_calendar") val closuresCalendar: Boolean = false,
    @SerialName("circulation_rules") val circulationRules: Boolean = false,
    // Pinakes 0.9.0 splits consultation-only copies off the rules matrix: with this switch on
    // and `circulation_rules` off, `loanable` can still be false. A server that predates the
    // split omits the key and ties consultation to `circulation_rules`, as before.
    @SerialName("consultation_only") val consultationOnly: Boolean = false,
    // Mobile API 1.10.0: the effective state of every other Pinakes 0.9.0 module.
    val stocktake: Boolean = false,
    val marc: Boolean = false,
    @SerialName("visitor_log") val visitorLog: Boolean = false,
    @SerialName("catalogue_cards") val catalogueCards: Boolean = false,
    val suppliers: Boolean = false,
    @SerialName("rda_types") val rdaTypes: Boolean = false,
    @SerialName("patron_cards") val patronCards: Boolean = false,
    @SerialName("user_import") val userImport: Boolean = false,
    @SerialName("patron_photos") val patronPhotos: Boolean = false,
    @SerialName("automatic_card_expiry") val automaticCardExpiry: Boolean = false,
    @SerialName("automatic_fines") val automaticFines: Boolean = false,
    @SerialName("debt_block") val debtBlock: Boolean = false,
    @SerialName("loss_penalties") val lossPenalties: Boolean = false,
    @SerialName("attendance_retention") val attendanceRetention: Boolean = false,
    // Mobile API 1.10.0 staff areas of the 0.9.0 modules. Older servers omit them: hidden.
    @SerialName("staff_patrons") val staffPatrons: Boolean = false,
    @SerialName("staff_ledger") val staffLedger: Boolean = false,
    @SerialName("staff_stocktake") val staffStocktake: Boolean = false,
    @SerialName("staff_library_settings") val staffLibrarySettings: Boolean = false,
    @SerialName("staff_circulation_rules") val staffCirculationRules: Boolean = false,
    @SerialName("staff_closures_calendar") val staffClosuresCalendar: Boolean = false,
    @SerialName("staff_suppliers") val staffSuppliers: Boolean = false,
    @SerialName("staff_catalogue_cards") val staffCatalogueCards: Boolean = false,
    @SerialName("staff_marc") val staffMarc: Boolean = false,
    @SerialName("staff_attendance") val staffAttendance: Boolean = false,
    // Mobile API 1.11.0 (Pinakes 0.9.2): a check-in may name a member picked from the search.
    @SerialName("staff_attendance_member_pick") val staffAttendanceMemberPick: Boolean = false,
    // Mobile API 1.13.0 (Pinakes 0.9.9): GET /staff/books reads `status` and `wanted` and
    // sends `status` on every row, the web book list's filters. Older servers omit it.
    @SerialName("staff_book_filters") val staffBookFilters: Boolean = false,
    @SerialName("staff_statistics") val staffStatistics: Boolean = false,
    @SerialName("staff_user_import") val staffUserImport: Boolean = false,
)

// ---------- Auth ----------
@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
    @SerialName("device_id") val deviceId: String,
    val platform: String = "android", // "android" | "ios" | "other"
)

@Serializable
data class LoginResponse(
    val token: String,        // store securely — returned once
    val user: UserProfile,
)

@Serializable
data class RegisterResult(
    // Pinakes 0.9.7+: the same answer for a new and a registered address. Older servers
    // send neither key, and the app keeps its "wait for the library's approval" wording.
    @SerialName("email_verification") val emailVerification: Boolean? = null,
    @SerialName("requires_approval") val requiresApproval: Boolean? = null,
)

@Serializable
data class RegisterRequest(
    val nome: String,
    val cognome: String,
    val email: String,
    // telefono/indirizzo stay non-null but the screen may send "" when the instance
    // marks them optional (their required-ness is driven by the discovery schema).
    val telefono: String,
    val indirizzo: String,
    val password: String, // min 8, max 72
    @SerialName("password_confirm") val passwordConfirm: String,
    @SerialName("privacy_acceptance") val privacyAcceptance: Boolean,
    // Instance-defined custom registration fields, keyed by the field id (as a string) →
    // scalar value. checkbox → "1"/"". Omitted when the instance defines none (explicitNulls
    // = false drops the null). See [RegistrationFieldsPayload.customFields].
    @SerialName("custom_fields") val customFields: Map<String, String>? = null,
)

// ---------- Registration discovery ----------
// Mirrors GET /auth/registration-fields (public, no token). Tells the client which built-in
// fields the instance requires and what extra custom fields to render on the sign-up form.
@Serializable
data class RegistrationFieldsPayload(
    @SerialName("registration_enabled") val registrationEnabled: Boolean = false,
    // Config-driven built-ins only: keys are "cognome" | "telefono" | "indirizzo".
    @SerialName("builtin_fields") val builtinFields: Map<String, BuiltinFieldRule> = emptyMap(),
    @SerialName("custom_fields") val customFields: List<CustomFieldDef> = emptyList(),
    /**
     * Profile-only fields (`data_nascita`, `sesso`, `cod_fiscale`) and whether the library shows
     * them. Absent on servers before 0.8.5: every field stays visible there.
     */
    @SerialName("profile_fields") val profileFields: Map<String, ProfileFieldRule> = emptyMap(),
)

@Serializable
data class ProfileFieldRule(
    val visible: Boolean = true,
    val configurable: Boolean = false,
)

@Serializable
data class BuiltinFieldRule(
    val required: Boolean = false,
    val configurable: Boolean = false,
)

// One active custom field definition (matches RegistrationFields::apiDefinitions()). `options`
// is tolerated for forward-compat only — the current server emits neither it nor a select type.
@Serializable
data class CustomFieldDef(
    val id: Int = 0,
    val label: String = "",
    val type: String = "text", // text | textarea | email | url | number | checkbox
    val required: Boolean = false,
    val options: List<String> = emptyList(),
)

// A custom field with the current user's value (matches editableFieldsForUser() in GET /me).
@Serializable
data class CustomFieldValue(
    val id: Int = 0,
    val label: String = "",
    val type: String = "text", // text | textarea | email | url | number | checkbox
    val required: Boolean = false,
    val value: String = "",
)

@Serializable
data class ForgotRequest(val email: String)

// ---------- User ----------
@Serializable
data class UserProfile(
    val id: Int = 0,
    val nome: String = "",
    val cognome: String = "",
    val email: String = "",
    @SerialName("tipo_utente") val tipoUtente: String = "utente", // utente | staff | admin
    @SerialName("email_verificata") val emailVerificata: Boolean = false,
    val stato: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    // Editable profile fields GET /me returns (previously dropped by the model).
    val telefono: String? = null,
    val indirizzo: String? = null,
    @SerialName("data_nascita") val dataNascita: String? = null, // "yyyy-MM-dd"
    val sesso: String? = null,
    @SerialName("cod_fiscale") val codFiscale: String? = null,
    // Read-only membership fields.
    @SerialName("codice_tessera") val codiceTessera: String? = null,
    @SerialName("card_expires_at") val cardExpiresAt: String? = null,
    @SerialName("last_access_at") val lastAccessAt: String? = null,
    val locale: String? = null,
    // Instance-defined custom fields with the user's current values.
    @SerialName("custom_fields") val customFields: List<CustomFieldValue> = emptyList(),
    /** Fields the library hides (`sesso`, `cod_fiscale`); their keys are omitted from `/me`. */
    @SerialName("hidden_fields") val hiddenFields: List<String> = emptyList(),
    /** The reader's patron type (Pinakes 0.9.0 circulation rules); null when the server omits it. */
    @SerialName("patron_type") val patronType: PatronTypeRef? = null,
) {
    val fullName: String get() = listOf(nome, cognome).filter { it.isNotBlank() }.joinToString(" ")
}

@Serializable
data class UpdateProfileRequest(
    val nome: String? = null,
    val cognome: String? = null,
    val telefono: String? = null,
    val indirizzo: String? = null,
    @SerialName("data_nascita") val dataNascita: String? = null, // "yyyy-MM-dd"
    @SerialName("cod_fiscale") val codFiscale: String? = null,
    val sesso: String? = null,
    val locale: String? = null,
    // Only sent ids change; "" clears a field. Null → omitted (explicitNulls = false) so PATCH
    // stays partial.
    @SerialName("custom_fields") val customFields: Map<String, String>? = null,
)

@Serializable
data class ChangePasswordRequest(
    @SerialName("current_password") val currentPassword: String,
    val password: String, // min 8
    @SerialName("password_confirm") val passwordConfirm: String,
)

// ---------- Devices ----------
@Serializable
data class DeviceItem(
    val id: Int,
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
    val platform: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("last_used_at") val lastUsedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("is_current") val isCurrent: Boolean = false,
)

// ---------- Book ----------
// Field names mirror the LIVE API JSON (English, snake_case → camelCase via
// @SerialName). The OpenAPI contract file is stale on this point; the running
// CatalogController is the source of truth.
@Serializable
data class BookSummary(
    val id: Int = 0,
    val title: String = "",
    val subtitle: String? = null,
    val author: String? = null,        // single label, may be null
    val publisher: String? = null,
    val genre: String? = null,
    val year: Int? = null,
    val language: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    val isbn13: String? = null,
    @SerialName("isbn_set") val isbnSet: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null, // absolute
    @SerialName("copies_total") val copiesTotal: Int = 0,
    @SerialName("copies_available") val copiesAvailable: Int = 0,
    @SerialName("loanable_now") val loanableNow: Boolean = false,
) {
    val authorsLabel: String get() = author.orEmpty()

    /** A title is available when a copy can be borrowed right now. */
    val available: Boolean get() = loanableNow || copiesAvailable > 0
}

// BookDetail mirrors the detail endpoint: summary fields + richer metadata,
// nested availability/genre/location objects, author/publisher lists, and the
// authed-user personal_history.
@Serializable
data class BookDetail(
    val id: Int = 0,
    val title: String = "",
    val subtitle: String? = null,
    val year: Int? = null,
    val language: String? = null,
    val pages: Int? = null,
    val description: String? = null,
    val isbn13: String? = null,
    @SerialName("isbn_set") val isbnSet: String? = null,
    val isbn10: String? = null,
    val ean: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    val format: String? = null,
    val series: String? = null,
    val condition: String? = null,            // physical condition, when present
    @SerialName("cover_url") val coverUrl: String? = null,
    val genre: GenreLabel? = null,
    val publisher: String? = null,
    val authors: List<AuthorRef> = emptyList(),
    val availability: Availability = Availability(),
    val location: BookLocation? = null,
    @SerialName("personal_history") val personalHistory: PersonalHistory? = null,
    // Digital assets (live API keys). Nullable URLs + boolean flags.
    @SerialName("audio_url") val audioUrl: String? = null,
    @SerialName("has_audio") val hasAudio: Boolean = false,
    @SerialName("ebook_url") val ebookUrl: String? = null,
    @SerialName("ebook_format") val ebookFormat: String? = null, // "pdf" | "epub" | ...
    @SerialName("has_ebook") val hasEbook: Boolean = false,
    @SerialName("digital_attachments") val digitalAttachments: List<DigitalAttachment> = emptyList(),
    val citations: List<ArticleCitation> = emptyList(),
    @SerialName("ris_url") val risUrl: String? = null,
    @SerialName("genre_path") val genrePath: List<GenreRef> = emptyList(),
    val publishers: List<GenreRef> = emptyList(),
    val edition: String? = null,
    @SerialName("publication_place") val publicationPlace: String? = null,
) {
    val authorsLabel: String get() = authors.joinToString(", ") { it.name }
    val genreLabel: String? get() = genre?.name
    val locationLabel: String? get() = location?.label

    val copiesTotal: Int get() = availability.copiesTotal
    val copiesAvailable: Int get() = availability.copiesAvailable
    val loanableNow: Boolean get() = availability.loanableNow
    val available: Boolean get() = availability.loanableNow || availability.copiesAvailable > 0
    val digitalOnly: Boolean get() = copiesTotal == 0 && digitalFiles.any { it.kind == "ebook" || it.kind == "audio" }

    /** Old servers still advertise one audio and one ebook; list-aware servers own the list. */
    val digitalFiles: List<DigitalAttachment> get() = digitalAttachments.ifEmpty {
        listOfNotNull(
            audioUrl?.takeIf { hasAudio && it.isNotBlank() }?.let { DigitalAttachment(it, kind = "audio") },
            ebookUrl?.takeIf { hasEbook && it.isNotBlank() }?.let { DigitalAttachment(it, kind = "ebook") },
        )
    }.filter { it.safeUrl != null || it.locked }.let { files ->
        // A closed file has no address (the server sends url = null): several of them are
        // all "", so only the open ones are told apart by their address.
        val seen = HashSet<String>()
        files.filter { it.locked || seen.add(it.url) }
    }
}

/**
 * One digital file of a record. Servers from Pinakes 0.8.6 (issue #480) say who may open
 * it and what this reader may do: a closed file keeps its entry with an empty [url] and
 * the reason in [access]. Older servers send neither field, and every file is open.
 */
@Serializable
data class DigitalAttachment(
    val url: String = "",
    val label: String = "",
    val kind: String = "ebook",
    /** public | users | staff | loan, as resolved by the server; null on older servers. */
    val visibility: String? = null,
    /** granted | login_required | loan_required | staff_only; null on older servers (= granted). */
    val access: String? = null,
) {
    val locked: Boolean get() = access != null && access != ACCESS_GRANTED
    val safeUrl: String? get() = url.takeIf {
        val uri = runCatching { java.net.URI(it) }.getOrNull()
        uri?.scheme?.lowercase() in listOf("http", "https") && !uri?.host.isNullOrBlank()
    }

    /** When a signed link stops working (its pk_exp, in epoch seconds); null for an unsigned link. */
    val expiresAt: Long? get() = runCatching { java.net.URI(url).rawQuery }.getOrNull()
        ?.split('&')?.firstOrNull { it.startsWith("pk_exp=") }?.substringAfter('=')?.toLongOrNull()

    /** Identity of the file across signature renewals; keep every non-signature query parameter. */
    val resourceKey: String get() {
        val base = url.substringBefore('#').substringBefore('?')
        val query = runCatching { java.net.URI(url).rawQuery }.getOrNull()
            ?.split('&')?.filterNot { it.substringBefore('=') in setOf("pk_exp", "pk_uid", "pk_sig") }
            ?.filter { it.isNotEmpty() }?.sorted().orEmpty()
        return base + if (query.isEmpty()) "" else "?" + query.joinToString("&")
    }

    val format: String get() = runCatching { java.net.URI(url).path.substringAfterLast('.').uppercase() }.getOrDefault("")
    val isPdf: Boolean get() = format == "PDF"

    companion object {
        const val ACCESS_GRANTED = "granted"
        const val ACCESS_LOGIN_REQUIRED = "login_required"
        const val ACCESS_LOAN_REQUIRED = "loan_required"
    }
}

@Serializable
data class Availability(
    @SerialName("copies_total") val copiesTotal: Int = 0,
    @SerialName("copies_available") val copiesAvailable: Int = 0,
    @SerialName("loanable_now") val loanableNow: Boolean = false,
    // Why a title isn't free, for colour-coding: available | on_loan | reserved | unavailable.
    val state: String? = null,
)

@Serializable
data class AuthorRef(
    val id: Int = 0,
    val name: String = "",
    val role: String? = null,
)

@Serializable
data class GenreLabel(
    val id: Int? = null,
    val name: String? = null,
    val parent: String? = null,
    val grandparent: String? = null,
    val subgenre: String? = null,
)

@Serializable
data class BookLocation(
    val label: String? = null,
    @SerialName("shelf_id") val shelfId: Int? = null,
    @SerialName("shelf_unit_id") val shelfUnitId: Int? = null,
    val position: Int? = null,
)

@Serializable
data class PersonalHistory(
    @SerialName("has_read") val hasRead: Boolean = false,
    @SerialName("has_reserved") val hasReserved: Boolean = false,
    @SerialName("has_wishlisted") val hasWishlisted: Boolean = false,
    @SerialName("has_active_loan") val hasActiveLoan: Boolean = false,
    @SerialName("has_pending_request") val hasPendingRequest: Boolean = false,
)

@Serializable
data class GenreNode(
    val id: Int = 0,
    // The API serializes the genre label as "name" (English); the old "nome"
    // never deserialized, so genre filter chips rendered blank.
    val name: String = "",
    val children: List<GenreNode> = emptyList(),
)

// A distinct language value actually present in the catalogue, with its book
// count — from GET /catalog/languages. `libri.lingua` is unnormalized free text,
// so the filter must send the REAL value (e.g. "Deutsch") rather than a
// hardcoded ISO code, otherwise language filtering returns nothing (issue #282).
@Serializable
data class CatalogLanguage(
    val language: String = "",
    val count: Int = 0,
)

// ---------- Loans / reservations ----------
@Serializable
data class LoansData(
    val pending: List<LoanItem> = emptyList(),
    val active: List<LoanItem> = emptyList(),
    val history: List<LoanItem> = emptyList(),
)

@Serializable
data class LoanItem(
    val id: Int = 0,
    @SerialName("book_id") val bookId: Int = 0,
    val title: String = "",
    @SerialName("cover_url") val coverUrl: String? = null,
    val status: String = "", // in_corso | concluso | in_scadenza | scaduto | prenotato | in_attesa
    // Additive Mobile API 1.4.3 fallback for states unknown to this app version.
    @SerialName("status_label") val statusLabel: String? = null,
    // Date the request was created. This is the honest timeline date for
    // cancelled/expired requests that never became a physical loan.
    @SerialName("requested_at") val requestedAt: String? = null,
    @SerialName("loaned_at") val loanedAt: String? = null,
    @SerialName("due_at") val dueAt: String? = null,
    @SerialName("effective_due_at") val effectiveDueAt: String? = null,
    // Nullable for older servers: only the server knows branch closures and library time.
    @SerialName("is_overdue") val isOverdue: Boolean? = null,
    // Computed in the library timezone; do not re-derive from device LocalDate.
    @SerialName("due_attention") val dueAttention: Boolean = false,
    // Mobile API 1.12.0: last day to collect a da_ritirare loan, already moved past the
    // copy branch closures by the server. Null for other states and on older servers.
    @SerialName("pickup_deadline") val pickupDeadline: String? = null,
    @SerialName("returned_at") val returnedAt: String? = null,
    val renewals: Int? = null,
    // Mobile API 1.4.4 presentation hint; DELETE /loans/{id} revalidates it.
    val cancellable: Boolean = false,
) {
    val displayDueAt: String? get() = effectiveDueAt ?: dueAt
}

@Serializable
data class ReservationItem(
    val id: Int = 0,
    @SerialName("book_id") val bookId: Int = 0,
    val title: String = "",
    @SerialName("cover_url") val coverUrl: String? = null,
    val status: String = "",
    @SerialName("queue_position") val queuePosition: Int? = null,
    @SerialName("requested_from") val requestedFrom: String? = null,
    @SerialName("requested_to") val requestedTo: String? = null,
    @SerialName("reserved_at") val reservedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
)

/** A patron type (`tipologia lettore`) as `/me` names it. */
@Serializable
data class PatronTypeRef(
    val code: String? = null,
    val name: String? = null,
)

// ---------- Availability calendar ----------
// Mirrors GET /catalog/books/{id}/availability — ~180 days of per-day availability
// used to drive the colored loan-request calendar (matches the website).
@Serializable
data class AvailabilityCalendar(
    @SerialName("total_copies") val totalCopies: Int = 0,
    @SerialName("earliest_available") val earliestAvailable: String? = null, // "yyyy-MM-dd"
    @SerialName("unavailable_dates") val unavailableDates: List<String> = emptyList(),
    val days: List<AvailabilityDay> = emptyList(),
    // Days POST /reservations adds to the chosen start to set the return date (Mobile API
    // 1.8.1). Null on older servers: the dialog then names the standard period without a date.
    @SerialName("loan_duration_days") val loanDurationDays: Int? = null,
    // Longest loan POST /reservations accepts through end_date (Mobile API 1.8.2); null on older servers.
    @SerialName("max_loan_duration_days") val maxLoanDurationDays: Int? = null,
    // Closures calendar (Mobile API 1.9.0): days the library is closed. Not a start/pickup
    // day; a return date on one moves to the next open day. Empty on older servers.
    @SerialName("closed_dates") val closedDates: List<String> = emptyList(),
    // Circulation rules of the reader's patron type (Mobile API 1.9.0). False `loanable` =
    // consultation only (POST /reservations answers 409 not_loanable); false
    // `reservations_enabled` = no waitlist (409 reservations_disabled). Older servers omit
    // both, which reads as the behaviour they always had.
    val loanable: Boolean = true,
    @SerialName("reservations_enabled") val reservationsEnabled: Boolean = true,
)

@Serializable
data class AvailabilityDay(
    val date: String = "",          // "yyyy-MM-dd"
    val available: Int = 0,
    val loaned: Int = 0,
    val reserved: Int = 0,
    val state: String = "free",     // "free" | "partial" | "full"
)

@Serializable
data class ReservationRequest(
    @SerialName("book_id") val bookId: Int,
    // Single desired start date "yyyy-MM-dd"; the backend sets the return from the library's
    // configured loan duration (same as the website). This is the authoritative field the
    // request flow sends.
    @SerialName("desired_date") val desiredDate: String? = null,
    @SerialName("start_date") val startDate: String? = null, // legacy/compat, yyyy-MM-dd
    // Optional return date (Mobile API 1.8.2): the day before a fully-booked day when the
    // library's duration would cross it (see LoanWindow). Omitted, the server adds the duration.
    @SerialName("end_date") val endDate: String? = null,     // yyyy-MM-dd
)

/** Authoritative result of POST /reservations (loan request or FIFO reservation). */
@Serializable
data class CirculationRequestResult(
    val type: String = "", // loan | reservation
    @SerialName("book_id") val bookId: Int = 0,
    @SerialName("loan_id") val loanId: Int? = null,
    @SerialName("auto_approved") val autoApproved: Boolean? = null,
    val status: String? = null, // pendente | da_ritirare | prenotato (Pinakes 0.9.0)
    // Start day of an approved loan that begins on a later open day (`prenotato`): the library
    // is closed today. Null otherwise, and on servers before Pinakes 0.9.0.
    @SerialName("start_date") val startDate: String? = null,
) {
    val kind: CirculationRequestKind
        get() = when {
            type == "reservation" -> CirculationRequestKind.Reservation
            // Approved, but it starts on the next open day: not waiting at the desk yet.
            type == "loan" && status == "prenotato" -> CirculationRequestKind.LoanScheduled
            type == "loan" && (autoApproved == true || status == "da_ritirare") ->
                CirculationRequestKind.LoanReadyForPickup
            type == "loan" && (autoApproved == false || status in setOf("pendente", "in_attesa")) ->
                CirculationRequestKind.LoanPending
            else -> CirculationRequestKind.Unknown
        }
}

enum class CirculationRequestKind {
    Reservation,
    LoanPending,
    LoanReadyForPickup,
    /** Approved and starting on a later open day (`prenotato`, with `start_date`). */
    LoanScheduled,
    Unknown,
}

// ---------- Wishlist ----------
@Serializable
data class WishlistItem(
    @SerialName("book_id") val bookId: Int = 0,
    val title: String = "",
    val author: String? = null,
    val year: Int? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("copies_available") val copiesAvailable: Int = 0,
    @SerialName("loanable_now") val loanableNow: Boolean = false,
) {
    val available: Boolean get() = loanableNow || copiesAvailable > 0
}

@Serializable
data class WishlistAddRequest(@SerialName("book_id") val bookId: Int)

// ---------- Messaging / notifications ----------
@Serializable
data class MessageRequest(
    val subject: String, // max 255
    val body: String,    // max 5000
)

@Serializable
data class NotificationItem(
    val id: String = "", // opaque
    val type: String = "", // loan_due | loan_overdue | reservation_ready | new_message | book_available
    val title: String = "",
    val message: String = "",
    @SerialName("book_id") val bookId: Int? = null,
    val date: String? = null,
    // The derived in-app feed has no read-state; default keeps UI styling stable.
    val read: Boolean = false,
)

// ---------- Push ----------
@Serializable
data class PushSubscribeRequest(
    val provider: String, // "unifiedpush" | "fcm"
    val endpoint: String? = null,        // UnifiedPush distributor endpoint
    @SerialName("public_key") val publicKey: String? = null, // WebPush ECDH pub
    val auth: String? = null,            // WebPush auth secret
    @SerialName("registration_id") val registrationId: String? = null, // FCM
)

@Serializable
data class PushPrefs(
    @SerialName("loan_due") val loanDue: Boolean? = null,
    @SerialName("loan_overdue") val loanOverdue: Boolean? = null,
    @SerialName("reservation_ready") val reservationReady: Boolean? = null,
    @SerialName("new_message") val newMessage: Boolean? = null,
    @SerialName("book_available") val bookAvailable: Boolean? = null,
    @SerialName("quiet_start") val quietStart: String? = null, // "HH:MM"
    @SerialName("quiet_end") val quietEnd: String? = null,     // "HH:MM"
)

// ---------- Reviews ----------
// Mirrors GET /catalog/books/{id}/reviews: aggregate rating + the current user's own
// review (if any) + the page of other users' reviews. Same feature as the website: a user
// who has borrowed a title can leave a 1–5 star rating with optional text; everyone reads them.
@Serializable
data class BookReviews(
    val average: Double = 0.0,
    val count: Int = 0,
    // Star distribution "1".."5" -> how many reviews gave that many stars.
    val distribution: Map<String, Int> = emptyMap(),
    // The authenticated user's own review for this book, when present (edit/delete target).
    val mine: Review? = null,
    // Whether the user is eligible to review (server-authoritative: has borrowed the book).
    @SerialName("can_review") val canReview: Boolean = false,
    // Other users' reviews (excludes [mine]); paginated via meta.next_cursor.
    val items: List<Review> = emptyList(),
)

@Serializable
data class Review(
    val id: Int = 0,
    val rating: Int = 0,          // 1..5
    val text: String? = null,
    @SerialName("user_name") val userName: String = "",
    @SerialName("is_mine") val isMine: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/** Body for PUT /catalog/books/{id}/reviews — upsert the current user's review. */
@Serializable
data class ReviewRequest(
    val rating: Int,             // 1..5
    val text: String? = null,    // optional free text, max 2000
)

/** One row of GET /me/reviews — the user's own review with enough book info to render + navigate. */
@Serializable
data class MyReview(
    val id: Int = 0,
    @SerialName("book_id") val bookId: Int = 0,
    @SerialName("book_title") val bookTitle: String = "",
    @SerialName("book_author") val bookAuthor: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val rating: Int = 0,
    val text: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class GenreRef(val id: Int = 0, val name: String = "")
