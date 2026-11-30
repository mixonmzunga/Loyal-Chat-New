package com.example.backend

sealed class BackendException(
    override val message: String,
    val isRetryable: Boolean = false
) : Exception(message) {

    class NotConfiguredException(
        message: String = "Backend setup is incomplete. Configure SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets."
    ) : BackendException(message, isRetryable = false)

    class NetworkUnavailableException(
        message: String = "No internet connection. Check your network and try again."
    ) : BackendException(message, isRetryable = true)

    class UnauthorizedException(
        message: String = "Your session expired. Please verify your phone number again."
    ) : BackendException(message, isRetryable = false)

    class PermissionDeniedException(
        message: String = "You do not have permission to perform this action."
    ) : BackendException(message, isRetryable = false)

    class ConflictException(
        message: String = "This record already exists."
    ) : BackendException(message, isRetryable = false)

    class NotFoundException(
        message: String = "The requested item was not found or was deleted."
    ) : BackendException(message, isRetryable = false)

    class ValidationException(
        message: String
    ) : BackendException(message, isRetryable = false)

    class UploadFailedException(
        message: String = "File upload failed. Please try again."
    ) : BackendException(message, isRetryable = true)

    class ServerException(
        message: String = "Request failed. Please try again."
    ) : BackendException(message, isRetryable = true)
}

fun Throwable.toUserReadableMessage(): String = when (this) {
    is BackendException -> message
    else -> message?.takeIf { it.isNotBlank() } ?: "Something went wrong. Please try again."
}
