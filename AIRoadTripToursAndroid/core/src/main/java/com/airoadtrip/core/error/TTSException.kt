package com.airoadtrip.core.error

sealed class TTSException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class InitializationFailed(cause: Throwable? = null) : TTSException("TTS initialization failed", cause)
    class LanguageNotSupported(cause: Throwable? = null) : TTSException("TTS language not supported", cause)
}
