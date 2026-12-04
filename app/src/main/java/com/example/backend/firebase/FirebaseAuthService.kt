package com.example.backend.firebase

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.BuildConfig
import com.example.backend.BackendException
import com.example.backend.validation.InputValidators
import com.example.backend.validation.ValidationResult
import com.example.config.BackendConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class AuthUserSession(
    val firebaseUid: String,
    val phoneNumber: String,
    val isSignUpFlow: Boolean = false
)

enum class OtpStatus {
    IDLE,
    SENDING_CODE,
    CODE_SENT,
    VERIFYING,
    VERIFIED,
    ERROR
}

data class PhoneVerificationState(
    val status: OtpStatus = OtpStatus.IDLE,
    val phoneE164: String = "",
    val fullNameForSignUp: String = "",
    val isSignUp: Boolean = false,
    val verificationId: String? = null,
    val resendCountdownSeconds: Int = 0,
    val errorMessage: String? = null
)

interface AuthTokenProvider {
    val currentSession: StateFlow<AuthUserSession?>
    suspend fun getIdToken(forceRefresh: Boolean = false): String?
    fun signOut()
}

interface PhoneAuthController : AuthTokenProvider {
    val verificationState: StateFlow<PhoneVerificationState>
    fun restoreSession()
    suspend fun sendOtp(
        activity: Activity,
        phoneE164: String,
        fullName: String,
        isSignUp: Boolean,
        isResend: Boolean = false
    ): Result<Unit>

    suspend fun verifyOtp(code: String): Result<AuthUserSession>
    fun tickCountdown()
    fun clearVerificationError()
    fun resetVerification()
}

class FirebaseAuthService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()
) : PhoneAuthController {

    private val auth: FirebaseAuth by lazy { Firebase.auth }
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var roleSyncedForUid: String? = null

    private val _currentSession = MutableStateFlow<AuthUserSession?>(null)
    override val currentSession: StateFlow<AuthUserSession?> = _currentSession.asStateFlow()

    private val _verificationState = MutableStateFlow(PhoneVerificationState())
    override val verificationState: StateFlow<PhoneVerificationState> = _verificationState.asStateFlow()

    override fun restoreSession() {
        val current = auth.currentUser
        if (current != null && _currentSession.value?.firebaseUid != current.uid) {
            _currentSession.value = current.toSession()
        }
        if (authStateListener == null) {
            val listener = FirebaseAuth.AuthStateListener { fbAuth ->
                val user = fbAuth.currentUser
                if (user == null) {
                    roleSyncedForUid = null
                    _currentSession.value = null
                } else {
                    _currentSession.update { prev ->
                        if (prev?.firebaseUid == user.uid) prev else user.toSession()
                    }
                }
            }
            authStateListener = listener
            auth.addAuthStateListener(listener)
        }
    }

    override suspend fun sendOtp(
        activity: Activity,
        phoneE164: String,
        fullName: String,
        isSignUp: Boolean,
        isResend: Boolean
    ): Result<Unit> {
        val currentState = _verificationState.value
        if (currentState.status == OtpStatus.SENDING_CODE || currentState.status == OtpStatus.VERIFYING) {
            return Result.failure(BackendException.ValidationException("Verification request already in progress."))
        }
        if (isResend && currentState.resendCountdownSeconds > 0) {
            return Result.failure(
                BackendException.ValidationException(
                    "Please wait ${currentState.resendCountdownSeconds}s before requesting a new code."
                )
            )
        }

        _verificationState.update {
            it.copy(
                status = OtpStatus.SENDING_CODE,
                phoneE164 = phoneE164,
                fullNameForSignUp = fullName,
                isSignUp = isSignUp,
                errorMessage = null
            )
        }

        return suspendCancellableCoroutine { cont ->
            val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    // Instant / auto-retrieval verified by Play Services
                    auth.signInWithCredential(credential)
                        .addOnSuccessListener { result ->
                            val session = result.user?.toSession(isSignUp)
                            _currentSession.value = session
                            _verificationState.update {
                                it.copy(
                                    status = OtpStatus.VERIFIED,
                                    errorMessage = null
                                )
                            }
                            if (cont.isActive) cont.resume(Result.success(Unit))
                        }
                        .addOnFailureListener { ex ->
                            val mapped = mapFirebaseException(ex)
                            _verificationState.update {
                                it.copy(status = OtpStatus.ERROR, errorMessage = mapped.message)
                            }
                            if (cont.isActive) cont.resume(Result.failure(mapped))
                        }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    val mapped = mapFirebaseException(e)
                    _verificationState.update {
                        it.copy(status = OtpStatus.ERROR, errorMessage = mapped.message)
                    }
                    if (cont.isActive) cont.resume(Result.failure(mapped))
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken
                ) {
                    resendToken = token
                    _verificationState.update {
                        it.copy(
                            status = OtpStatus.CODE_SENT,
                            verificationId = verificationId,
                            resendCountdownSeconds = 60,
                            errorMessage = null
                        )
                    }
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }

                override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
                    _verificationState.update { state ->
                        state.copy(
                            verificationId = verificationId,
                            status = if (state.status == OtpStatus.SENDING_CODE) OtpStatus.CODE_SENT else state.status
                        )
                    }
                }
            }

            try {
                // On debug emulators or devices lacking Play Store, Play Integrity fails with
                // error -9 (CANNOT_BIND_TO_SERVICE). Skip straight to the reCAPTCHA fallback
                // while preserving Play Integrity on physical devices and all release builds.
                if (BuildConfig.DEBUG) {
                    runCatching {
                        auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(
                            shouldBypassPlayIntegrity(activity)
                        )
                    }
                }
                val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
                    .setPhoneNumber(phoneE164)
                    .setTimeout(60L, TimeUnit.SECONDS)
                    .setActivity(activity)
                    .setCallbacks(callbacks)
                if (isResend) {
                    resendToken?.let { optionsBuilder.setForceResendingToken(it) }
                }
                PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
            } catch (t: Throwable) {
                val mapped = mapFirebaseException(t)
                _verificationState.update {
                    it.copy(status = OtpStatus.ERROR, errorMessage = mapped.message)
                }
                if (cont.isActive) cont.resume(Result.failure(mapped))
            }
        }
    }

    override suspend fun verifyOtp(code: String): Result<AuthUserSession> {
        val codeValidation = InputValidators.validateOtpCode(code)
        if (codeValidation is ValidationResult.Invalid) {
            _verificationState.update { it.copy(errorMessage = codeValidation.message) }
            return Result.failure(BackendException.ValidationException(codeValidation.message))
        }
        val cleanCode = (codeValidation as ValidationResult.Valid).value

        val currentVerifId = _verificationState.value.verificationId
        if (currentVerifId.isNullOrBlank()) {
            val msg = "Verification session not initialized or expired. Request a new code."
            _verificationState.update { it.copy(status = OtpStatus.ERROR, errorMessage = msg) }
            return Result.failure(BackendException.UnauthorizedException(msg))
        }

        val isSignUp = _verificationState.value.isSignUp
        _verificationState.update { it.copy(status = OtpStatus.VERIFYING, errorMessage = null) }

        return suspendCancellableCoroutine { cont ->
            val credential = PhoneAuthProvider.getCredential(currentVerifId, cleanCode)
            auth.signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user == null) {
                        val err = BackendException.UnauthorizedException("Firebase authentication did not return a user.")
                        _verificationState.update { it.copy(status = OtpStatus.ERROR, errorMessage = err.message) }
                        if (cont.isActive) cont.resume(Result.failure(err))
                        return@addOnSuccessListener
                    }
                    val session = user.toSession(isSignUp)
                    _currentSession.value = session
                    _verificationState.update { it.copy(status = OtpStatus.VERIFIED, errorMessage = null) }
                    if (cont.isActive) cont.resume(Result.success(session))
                }
                .addOnFailureListener { ex ->
                    val mapped = mapFirebaseException(ex)
                    _verificationState.update {
                        it.copy(status = OtpStatus.CODE_SENT, errorMessage = mapped.message)
                    }
                    if (cont.isActive) cont.resume(Result.failure(mapped))
                }
        }
    }

    override suspend fun getIdToken(forceRefresh: Boolean): String? {
        val user = auth.currentUser ?: return null
        val token = fetchFirebaseToken(user, forceRefresh) ?: return null

        if (hasAuthenticatedRoleClaim(token)) {
            roleSyncedForUid = user.uid
            return token
        }

        // If an optional server-side role-claim Edge Function URL is configured and this UID
        // hasn't synced its `role: "authenticated"` claim yet, call it and refresh the token.
        val claimFnUrl = BackendConfig.firebaseClaimFunctionUrl
        if (claimFnUrl.isNotBlank() && roleSyncedForUid != user.uid) {
            val synced = syncAuthenticatedClaim(claimFnUrl, token)
            if (synced) {
                roleSyncedForUid = user.uid
                return fetchFirebaseToken(user, forceRefresh = true) ?: token
            }
        }
        return token
    }

    private suspend fun fetchFirebaseToken(user: FirebaseUser, forceRefresh: Boolean): String? =
        suspendCancellableCoroutine { cont ->
            user.getIdToken(forceRefresh)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.token)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    private suspend fun syncAuthenticatedClaim(functionUrl: String, idToken: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(functionUrl)
                    .post("{}".toRequestBody("application/json".toMediaType()))
                    .addHeader("Authorization", "Bearer $idToken")
                    .apply {
                        if (BackendConfig.supabasePublishableKey.isNotBlank()) {
                            addHeader("apikey", BackendConfig.supabasePublishableKey)
                        }
                    }
                    .build()
                httpClient.newCall(request).execute().use { response -> response.isSuccessful }
            } catch (_: Exception) {
                false
            }
        }

    override fun tickCountdown() {
        _verificationState.update { state ->
            if (state.resendCountdownSeconds > 0) {
                state.copy(resendCountdownSeconds = state.resendCountdownSeconds - 1)
            } else state
        }
    }

    override fun clearVerificationError() {
        _verificationState.update { it.copy(errorMessage = null) }
    }

    override fun resetVerification() {
        resendToken = null
        _verificationState.value = PhoneVerificationState()
    }

    override fun signOut() {
        roleSyncedForUid = null
        resendToken = null
        auth.signOut()
        _currentSession.value = null
        _verificationState.value = PhoneVerificationState()
    }

    private fun FirebaseUser.toSession(isSignUp: Boolean = false): AuthUserSession =
        AuthUserSession(
            firebaseUid = uid,
            phoneNumber = phoneNumber.orEmpty(),
            isSignUpFlow = isSignUp
        )

    private fun mapFirebaseException(ex: Throwable): BackendException {
        if (ex is BackendException) return ex
        if (ex is FirebaseNetworkException) {
            return BackendException.NetworkUnavailableException(
                "No internet connection while contacting Firebase Authentication."
            )
        }
        if (ex is FirebaseTooManyRequestsException) {
            return BackendException.ValidationException(
                "Too many SMS verification attempts from this device. Please wait a bit before trying again."
            )
        }
        if (ex is FirebaseAuthInvalidCredentialsException) {
            return mapFirebaseErrorDetails(ex.errorCode, ex.localizedMessage)
        }
        if (ex is FirebaseAuthException) {
            return mapFirebaseErrorDetails(ex.errorCode, ex.localizedMessage)
        }
        return mapFirebaseErrorDetails(null, ex.localizedMessage ?: ex.message)
    }

    internal companion object {
        internal fun mapFirebaseErrorDetails(errorCode: String?, rawMessage: String?): BackendException {
            val code = errorCode.orEmpty().uppercase()
            val msg = rawMessage.orEmpty()
            val lowerMsg = msg.lowercase()

            return when {
                code == "ERROR_OPERATION_NOT_ALLOWED" ||
                    lowerMsg.contains("17006") ||
                    lowerMsg.contains("operation_not_allowed") ||
                    lowerMsg.contains("operation is not allowed") ->
                    BackendException.NotConfiguredException(
                        "Phone Sign-In is disabled or restricted in Firebase Console (code 17006). Enable Authentication -> Sign-in method -> Phone for project gen-lang-client-0598048525 and allow your SMS region (+265)."
                    )

                code == "ERROR_INVALID_VERIFICATION_CODE" ->
                    BackendException.ValidationException(
                        "Incorrect 6-digit verification code. Check the SMS and try again."
                    )

                code == "ERROR_SESSION_EXPIRED" ->
                    BackendException.UnauthorizedException(
                        "Verification code expired. Tap Resend Code to get a new SMS."
                    )

                code == "ERROR_INVALID_PHONE_NUMBER" ->
                    BackendException.ValidationException(
                        "Invalid phone number format. Include your country code."
                    )

                code == "ERROR_QUOTA_EXCEEDED" ||
                    code == "ERROR_TOO_MANY_REQUESTS" ||
                    lowerMsg.contains("quota exceeded") ||
                    lowerMsg.contains("too many requests") ->
                    BackendException.ValidationException(
                        "SMS verification quota or rate limit reached. Wait a moment or use a Firebase Console Test Phone Number."
                    )

                code == "ERROR_APP_NOT_AUTHORIZED" ||
                    code == "ERROR_INVALID_APP_CREDENTIAL" ||
                    code == "ERROR_CAPTCHA_CHECK_FAILED" ||
                    code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
                    lowerMsg.contains("integrity api error") ||
                    lowerMsg.contains("cannot_bind_to_service") ||
                    lowerMsg.contains("recaptcha") ||
                    lowerMsg.contains("app verification") ||
                    lowerMsg.contains("not authorized") ->
                    BackendException.NotConfiguredException(
                        "App verification via Play Integrity / reCAPTCHA failed on this device or emulator. Confirm SHA-1/SHA-256 fingerprints in Firebase Console or add a Test Phone Number under Phone Sign-In settings."
                    )

                else ->
                    BackendException.ServerException(
                        msg.ifBlank { "Phone verification failed." }
                    )
            }
        }

        internal fun isEmulatorBuild(
            fingerprint: String = Build.FINGERPRINT.orEmpty(),
            model: String = Build.MODEL.orEmpty(),
            hardware: String = Build.HARDWARE.orEmpty(),
            product: String = Build.PRODUCT.orEmpty(),
            manufacturer: String = Build.MANUFACTURER.orEmpty()
        ): Boolean {
            val fp = fingerprint.lowercase()
            val m = model.lowercase()
            val hw = hardware.lowercase()
            val prod = product.lowercase()
            val mfg = manufacturer.lowercase()
            return fp.startsWith("generic") ||
                fp.startsWith("unknown") ||
                fp.contains("emulator") ||
                m.contains("google_sdk") ||
                m.contains("emulator") ||
                m.contains("android sdk built for") ||
                m.contains("cuttlefish") ||
                hw.contains("goldfish") ||
                hw.contains("ranchu") ||
                hw.contains("cutf_cvm") ||
                prod.contains("sdk_gphone") ||
                prod.contains("emulator") ||
                prod.contains("simulator") ||
                prod.contains("vbox86p") ||
                prod.contains("vsoc_") ||
                mfg.contains("genymotion")
        }

        private fun shouldBypassPlayIntegrity(context: Context): Boolean {
            if (isEmulatorBuild()) return true
            val hasPlayStore = runCatching {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.getApplicationInfo(
                        "com.android.vending",
                        PackageManager.ApplicationInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    context.packageManager.getApplicationInfo("com.android.vending", 0)
                }
                appInfo.enabled
            }.getOrDefault(false)
            return !hasPlayStore
        }

        internal fun hasAuthenticatedRoleClaim(jwt: String): Boolean {
            return try {
                val parts = jwt.split('.')
                if (parts.size < 2) return false
                val decodedBytes = java.util.Base64.getUrlDecoder().decode(parts[1])
                val payloadJson = String(decodedBytes, Charsets.UTF_8)
                val parsed = com.example.backend.supabase.SupabaseJson.parseObject(payloadJson)
                (parsed?.get("role") as? String) == "authenticated"
            } catch (_: Exception) {
                false
            }
        }
    }
}
