package com.example.backend.firebase

import android.app.Activity
import com.example.backend.BackendException
import com.example.backend.validation.InputValidators
import com.example.backend.validation.ValidationResult
import com.example.config.BackendConfig
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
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
    private val httpClient: OkHttpClient = OkHttpClient()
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
        _currentSession.value = current?.toSession()
        if (authStateListener == null) {
            val listener = FirebaseAuth.AuthStateListener { fbAuth ->
                val user = fbAuth.currentUser
                _currentSession.value = user?.toSession()
                if (user == null) {
                    roleSyncedForUid = null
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
            }

            try {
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
            return when (ex.errorCode) {
                "ERROR_INVALID_VERIFICATION_CODE" ->
                    BackendException.ValidationException("Incorrect 6-digit verification code. Check the SMS and try again.")
                "ERROR_SESSION_EXPIRED" ->
                    BackendException.UnauthorizedException("Verification code expired. Tap Resend Code to get a new SMS.")
                "ERROR_INVALID_PHONE_NUMBER" ->
                    BackendException.ValidationException("Invalid phone number format. Include your country code.")
                else ->
                    BackendException.ValidationException(ex.localizedMessage ?: "Invalid verification credentials.")
            }
        }
        val msg = ex.localizedMessage ?: "Phone verification failed."
        return if (msg.contains("not authorized", ignoreCase = true) ||
            msg.contains("operation is not allowed", ignoreCase = true)
        ) {
            BackendException.NotConfiguredException(
                "Firebase Phone Auth or SMS region (+265) is not enabled in Firebase Console for this project."
            )
        } else {
            BackendException.ServerException(msg)
        }
    }
}
