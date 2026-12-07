package com.example.backend.validation

sealed class ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>()
    data class Invalid(val message: String) : ValidationResult<Nothing>()
}

enum class StorageBucket(
    val id: String,
    val maxBytes: Long,
    val allowedMimeTypes: Set<String>,
    val isPublic: Boolean
) {
    AVATARS(
        id = "avatars",
        maxBytes = 5L * 1024L * 1024L,
        allowedMimeTypes = setOf("image/jpeg", "image/png", "image/webp"),
        isPublic = true
    ),
    COVERS(
        id = "covers",
        maxBytes = 8L * 1024L * 1024L,
        allowedMimeTypes = setOf("image/jpeg", "image/png", "image/webp"),
        isPublic = true
    ),
    POST_MEDIA(
        id = "post-media",
        maxBytes = 50L * 1024L * 1024L,
        allowedMimeTypes = setOf(
            "image/jpeg", "image/png", "image/webp",
            "video/mp4", "video/quicktime", "video/webm"
        ),
        isPublic = true
    ),
    CHAT_ATTACHMENTS(
        id = "chat-attachments",
        maxBytes = 50L * 1024L * 1024L,
        allowedMimeTypes = setOf(
            "image/jpeg", "image/png", "image/webp",
            "video/mp4", "video/quicktime", "video/webm",
            "audio/mpeg", "audio/mp4", "audio/aac", "audio/ogg", "audio/wav", "audio/webm", "audio/3gpp",
            "application/pdf",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "application/vnd.ms-excel",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-powerpoint",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "text/plain",
            "text/csv",
            "application/zip",
            "application/x-zip-compressed",
            "application/octet-stream"
        ),
        isPublic = false
    ),
    GROUP_MEDIA(
        id = "group-media",
        maxBytes = 10L * 1024L * 1024L,
        allowedMimeTypes = setOf("image/jpeg", "image/png", "image/webp"),
        isPublic = true
    )
}

object InputValidators {
    private val e164Regex = Regex("^\\+[1-9][0-9]{6,14}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val usernameRegex = Regex("^[a-zA-Z0-9_.]{3,32}$")
    private val otpRegex = Regex("^[0-9]{6}$")

    /**
     * Normalizes user phone input + selected country dial code (default Malawi +265)
     * into strict E.164 format (e.g., +265999123456).
     */
    fun normalizeToE164(dialCode: String, rawPhone: String): ValidationResult<String> {
        val cleanDial = "+" + dialCode.filter { it.isDigit() }
        if (cleanDial.length < 2) {
            return ValidationResult.Invalid("Select a valid country dial code.")
        }

        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Enter your phone number.")
        }

        val digitsOnly = trimmed.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) {
            return ValidationResult.Invalid("Enter digits for your phone number.")
        }

        val dialDigits = cleanDial.drop(1)
        val normalized = when {
            trimmed.startsWith("+") -> "+$digitsOnly"
            trimmed.startsWith("00") -> "+${digitsOnly.drop(2)}"
            digitsOnly.startsWith(dialDigits) && digitsOnly.length >= dialDigits.length + 6 -> "+$digitsOnly"
            digitsOnly.startsWith("0") -> "$cleanDial${digitsOnly.dropWhile { it == '0' }}"
            else -> "$cleanDial$digitsOnly"
        }

        if (!e164Regex.matches(normalized)) {
            return ValidationResult.Invalid("Enter a valid phone number (e.g. $cleanDial 999 123 456).")
        }

        // Extra Malawi (+265) sanity check: local subscriber number is typically 9 digits (88/99/98/31/etc.) or 7-10
        if (cleanDial == "+265") {
            val subscriber = normalized.removePrefix("+265")
            if (subscriber.length !in 7..10) {
                return ValidationResult.Invalid("Malawi phone numbers should have 9 local digits after +265.")
            }
        }

        return ValidationResult.Valid(normalized)
    }

    fun validateFullName(name: String): ValidationResult<String> {
        val clean = name.trim()
        return when {
            clean.length < 2 -> ValidationResult.Invalid("Please enter your full name (at least 2 characters).")
            clean.length > 80 -> ValidationResult.Invalid("Full name must be 80 characters or fewer.")
            else -> ValidationResult.Valid(clean)
        }
    }

    fun normalizeAndValidateUsername(raw: String): ValidationResult<String> {
        val clean = raw.trim().removePrefix("@").lowercase()
        return when {
            clean.length < 3 -> ValidationResult.Invalid("Username must be at least 3 characters.")
            clean.length > 32 -> ValidationResult.Invalid("Username must be 32 characters or fewer.")
            !usernameRegex.matches(clean) -> ValidationResult.Invalid(
                "Username may only contain letters, numbers, underscores, and dots."
            )
            else -> ValidationResult.Valid(clean)
        }
    }

    fun validateEmail(rawEmail: String): ValidationResult<String> {
        val clean = rawEmail.trim().lowercase()
        return when {
            clean.isEmpty() -> ValidationResult.Invalid("Please enter your email address.")
            clean.length > 254 -> ValidationResult.Invalid("Email address is too long.")
            !emailRegex.matches(clean) -> ValidationResult.Invalid("Please enter a valid email address.")
            else -> ValidationResult.Valid(clean)
        }
    }

    fun validatePassword(rawPassword: String, isSignUp: Boolean): ValidationResult<String> {
        return when {
            rawPassword.isEmpty() -> ValidationResult.Invalid("Please enter your password.")
            isSignUp && rawPassword.length < 6 ->
                ValidationResult.Invalid("Password must be at least 6 characters.")
            rawPassword.length > 128 ->
                ValidationResult.Invalid("Password must be 128 characters or fewer.")
            else -> ValidationResult.Valid(rawPassword)
        }
    }

    fun generateDefaultUsername(fullName: String, identifier: String): String {
        val base = fullName.trim().lowercase().replace(Regex("[^a-z0-9]"), "")
            .take(18)
            .ifEmpty { "loyaluser" }
        val digits = identifier.filter { it.isDigit() }.takeLast(4)
        val suffix = if (digits.length >= 4) {
            digits
        } else {
            val hash = (identifier.lowercase().hashCode() and 0x7fffffff) % 9000 + 1000
            hash.toString()
        }
        return "${base}_$suffix".take(32)
    }

    fun validateOtpCode(code: String): ValidationResult<String> {
        val digits = code.filter { it.isDigit() }
        return if (otpRegex.matches(digits)) {
            ValidationResult.Valid(digits)
        } else {
            ValidationResult.Invalid("Enter the 6-digit verification code sent via SMS.")
        }
    }

    fun validateUpload(
        bucket: StorageBucket,
        mimeType: String?,
        sizeBytes: Long
    ): ValidationResult<String> {
        val normalizedMime = mimeType?.lowercase()?.substringBefore(';')?.trim().orEmpty()
        if (normalizedMime.isEmpty() || normalizedMime !in bucket.allowedMimeTypes) {
            return ValidationResult.Invalid(
                "Unsupported file type '$normalizedMime'. Allowed: ${bucket.allowedMimeTypes.joinToString()}"
            )
        }
        if (sizeBytes <= 0L) {
            return ValidationResult.Invalid("Selected file is empty.")
        }
        if (sizeBytes > bucket.maxBytes) {
            val maxMb = bucket.maxBytes / (1024L * 1024L)
            return ValidationResult.Invalid("File exceeds ${maxMb}MB limit for ${bucket.id}.")
        }
        return ValidationResult.Valid(normalizedMime)
    }
}
