package com.example.privacy

enum class ConnectionSecurityState {
    HOME,
    SECURE_HTTPS,
    INSECURE_HTTP,
    SSL_ERROR
}

data class SslErrorDetails(
    val url: String,
    val primaryErrorCode: Int,
    val reason: String
)

data class WebPageError(
    val url: String,
    val errorCode: Int,
    val description: String,
    val isBlockedScheme: Boolean = false
)
