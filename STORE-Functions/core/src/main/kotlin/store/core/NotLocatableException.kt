package store.core

class NotLocatableException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)