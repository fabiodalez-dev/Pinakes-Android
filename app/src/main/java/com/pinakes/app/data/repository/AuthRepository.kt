package com.pinakes.app.data.repository

import android.os.Build
import com.pinakes.app.data.local.LibraryDao
import com.pinakes.app.data.model.ForgotRequest
import com.pinakes.app.data.model.HealthPayload
import com.pinakes.app.data.model.LoginRequest
import com.pinakes.app.data.model.RegisterRequest
import com.pinakes.app.data.model.RegisterResult
import com.pinakes.app.data.model.RegistrationFieldsPayload
import com.pinakes.app.data.network.ApiResult
import com.pinakes.app.data.network.NetworkModule
import com.pinakes.app.data.network.apiCall
import com.pinakes.app.data.store.FeatureStore
import com.pinakes.app.data.store.SessionStore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Onboarding + authentication: instance discovery (`/health`), login (persists token + URL),
 * registration, password recovery and logout (revokes the current token).
 */
class AuthRepository(
    private val network: NetworkModule,
    private val session: SessionStore,
    private val features: FeatureStore,
    private val bookClub: BookClubRepository,
    private val periodicals: PeriodicalsRepository,
    private val catalog: CatalogRepository,
    /** Personal offline cache (loans, wishlist); purged whenever the signed-in user changes. */
    private val libraryCache: LibraryDao? = null,
) {

    /**
     * Discovery against a candidate instance URL. Does not persist anything — the caller decides
     * to continue based on [HealthPayload.appAccessEnabled] and the transport warning.
     */
    suspend fun discover(rawInstanceUrl: String, allowInsecure: Boolean = false): ApiResult<HealthDiscovery> {
        // Carry the onboarding toggle into the cleartext gate ONLY for the duration of this
        // probe: the instance isn't committed yet, so the persisted flag is still false and
        // would block a plain-HTTP health check. The NetworkModule OkHttp client is a shared
        // singleton, so the flag is reset in finally() — otherwise a toggle-on discovery that
        // fails or is abandoned would leave cleartext allowed for every later request. On a
        // successful connect, commitInstance() persists the real per-instance flag.
        session.pendingAllowInsecureHttp = allowInsecure
        try {
            val apiBaseUrl = NetworkModule.deriveApiBaseUrl(rawInstanceUrl, allowInsecure)
            val origin = NetworkModule.deriveOrigin(rawInstanceUrl, allowInsecure)
            val api = network.api(apiBaseUrl)
            return when (val res = apiCall { api.health() }) {
                is ApiResult.Success -> ApiResult.Success(
                    HealthDiscovery(
                        health = res.data,
                        origin = origin,
                        apiBaseUrl = apiBaseUrl,
                        insecureTransport = res.meta?.warning == "insecure_transport" ||
                            res.meta?.https == false,
                        transportAllowed = NetworkModule.isTransportAllowed(apiBaseUrl, allowInsecure),
                        allowInsecure = allowInsecure,
                    ),
                    res.meta,
                )
                is ApiResult.Failure -> res
            }
        } finally {
            session.pendingAllowInsecureHttp = false
        }
    }

    /** Persist the discovered instance so subsequent calls use it. */
    fun commitInstance(discovery: HealthDiscovery) {
        session.saveInstance(
            origin = discovery.origin,
            apiBaseUrl = discovery.apiBaseUrl,
            libraryName = discovery.health.name,
            allowInsecure = discovery.allowInsecure,
        )
        // Capture the instance feature flags from discovery so the UI is gated immediately.
        features.update(discovery.health)
        network.invalidate()
    }

    /**
     * Best-effort re-fetch of `/health` for the committed instance, to pick up a server-side
     * CATALOGUE-ONLY MODE change at app start / after login. On success the [FeatureStore] is
     * updated (reactively gating the UI); on failure the last-known flags are kept untouched.
     */
    suspend fun refreshHealth() {
        val instance = session.instanceUrl ?: return
        coroutineScope {
            // The core /health and the plugin probes are independent requests to the same
            // instance — run them concurrently so the refresh costs max(RTT), not the sum
            // (this path gates the post-login spinner).
            val bookClubProbe = async { bookClub.probeAvailability() }
            val periodicalsProbe = async { periodicals.probeAvailability() }
            var appAccessEnabled: Boolean? = null
            when (val res = apiCall { network.api().health() }) {
                is ApiResult.Success -> {
                    features.update(res.data)
                    appAccessEnabled = res.data.appAccessEnabled
                }
                is ApiResult.Failure -> { /* keep last-known flags; never lock the user out */ }
            }
            // A plugin's health endpoint may answer 2xx even when the instance has mobile
            // app access switched off — gate each section on the core flag so it hides
            // instead of rendering entries whose calls can only 403.
            val bookClubAvailable = bookClubProbe.await().let { if (appAccessEnabled == false) false else it }
            bookClub.applyAvailability(bookClubAvailable, probedInstanceUrl = instance)
            val periodicalsAvailable = periodicalsProbe.await().let { if (appAccessEnabled == false) false else it }
            periodicals.applyAvailability(periodicalsAvailable, probedInstanceUrl = instance)
        }
    }

    suspend fun login(email: String, password: String): ApiResult<Unit> {
        val api = network.api()
        val request = LoginRequest(
            email = email.trim(),
            password = password,
            deviceName = deviceName(),
            deviceId = session.deviceId,
            platform = "android",
        )
        return when (val res = apiCall { api.login(request) }) {
            is ApiResult.Success -> {
                // A different account may sign in on this device: never show the previous
                // user's cached loans or wishlist.
                runCatching { libraryCache?.clearAll() }
                session.saveToken(res.data.token)
                session.saveRole(res.data.user.tipoUtente)
                ApiResult.Success(Unit, res.meta)
            }
            is ApiResult.Failure -> res
        }
    }

    /**
     * Re-read the signed-in user (`GET /me`) to pick up a role change made on the server
     * (promoted to staff, or demoted). A 401 is already handled app-wide by the
     * AuthInterceptor; other failures keep the last known role.
     */
    suspend fun refreshSession() {
        if (!session.isLoggedIn()) return
        when (val res = apiCall { network.api().me() }) {
            is ApiResult.Success -> session.saveRole(res.data.tipoUtente)
            is ApiResult.Failure -> Unit
        }
    }

    /** Remember the role from a profile fetched elsewhere (Profile screen). */
    fun rememberRole(role: String?) = session.saveRole(role)

    /** The server refused a staff call (403): the role was revoked, hide the staff area. */
    fun forgetStaffRole() = session.saveRole(null)

    /**
     * Public discovery of the sign-up form schema (built-in required flags + custom fields) for
     * the committed instance. No token required.
     */
    suspend fun registrationFields(): ApiResult<RegistrationFieldsPayload> {
        val api = network.api()
        return apiCall { api.registrationFields() }
    }

    suspend fun register(
        nome: String,
        cognome: String,
        email: String,
        telefono: String,
        indirizzo: String,
        password: String,
        passwordConfirm: String,
        privacyAccepted: Boolean,
        customFields: Map<String, String>? = null,
    ): ApiResult<RegisterResult> {
        val api = network.api()
        val res = apiCall {
            api.register(
                RegisterRequest(
                    nome = nome.trim(),
                    cognome = cognome.trim(),
                    email = email.trim(),
                    telefono = telefono.trim(),
                    indirizzo = indirizzo.trim(),
                    password = password,
                    passwordConfirm = passwordConfirm,
                    privacyAcceptance = privacyAccepted,
                    customFields = customFields?.takeIf { it.isNotEmpty() },
                )
            )
        }
        // A 201 without a body is still a success: apiCall hands back Unit there.
        return when (res) {
            is ApiResult.Success -> ApiResult.Success((res.data as Any?) as? RegisterResult ?: RegisterResult(), res.meta)
            is ApiResult.Failure -> res
        }
    }

    suspend fun forgotPassword(email: String): ApiResult<Unit> {
        val api = network.api()
        return apiCall { api.forgotPassword(ForgotRequest(email.trim())) }
    }

    /** Revoke the current token server-side, then clear it locally regardless of the result. */
    suspend fun logout(): ApiResult<Unit> {
        val api = network.api()
        val result = apiCall { api.logout() }
        session.clearToken()
        runCatching { libraryCache?.clearAll() }
        // Drop the cached HTTP responses of the session that just ended: they were fetched
        // with a bearer token that no longer exists, and the cache is keyed by URL only.
        network.clearHttpCache()
        return result
    }

    /** Forget the instance entirely (back to onboarding). */
    suspend fun forgetInstance() {
        session.clearAll()
        features.clear() // resets the Book Club + Periodicals availability flags too
        // Purge the offline catalog cache (Room + in-memory ETags): it belongs to the old
        // instance and must never surface under the next library's name.
        catalog.clearCache()
        runCatching { libraryCache?.clearAll() }
        network.invalidate()
        // Same reasoning as the Room purge: a URL-keyed HTTP cache entry from the old
        // instance could otherwise be revalidated against the next library's server.
        network.clearHttpCache()
    }

    private fun deviceName(): String {
        val manufacturer = Build.MANUFACTURER?.replaceFirstChar { it.uppercase() } ?: ""
        val model = Build.MODEL ?: "Android"
        return listOf(manufacturer, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android device" }
    }
}

/** Result of `/health` discovery, ready to commit to [SessionStore]. */
data class HealthDiscovery(
    val health: HealthPayload,
    val origin: String,
    val apiBaseUrl: String,
    val insecureTransport: Boolean,
    val transportAllowed: Boolean,
    /** The user opted into plain-HTTP transport for this instance. */
    val allowInsecure: Boolean = false,
)
