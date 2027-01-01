package dev.venthen.space.domain.model

sealed class SpaceError(
    override val message: String,
    override val cause: Throwable? = null
) : Exception(message, cause) {
    class Unauthorized(message: String = "Your session has expired. Please sign in again.", cause: Throwable? = null) :
        SpaceError(message, cause)

    class Forbidden(message: String = "You are not authorized to perform this action.", cause: Throwable? = null) :
        SpaceError(message, cause)

    class NotFound(message: String = "The requested item or folder could not be found.", cause: Throwable? = null) :
        SpaceError(message, cause)

    class Validation(message: String, cause: Throwable? = null) :
        SpaceError(message, cause)

    class Network(
        message: String = "Network error. Please check your connection and try again.",
        val isTimeout: Boolean = false,
        cause: Throwable? = null
    ) : SpaceError(message, cause)

    class Server(message: String = "Server error. Please try again later.", cause: Throwable? = null) :
        SpaceError(message, cause)

    class Cancelled(message: String = "Operation cancelled.", cause: Throwable? = null) :
        SpaceError(message, cause)

    class Unknown(message: String = "An unexpected error occurred.", cause: Throwable? = null) :
        SpaceError(message, cause)
}

sealed interface SpaceResult<out T> {
    data class Success<T>(val data: T) : SpaceResult<T>
    data class Error(val error: SpaceError) : SpaceResult<Nothing>
}
