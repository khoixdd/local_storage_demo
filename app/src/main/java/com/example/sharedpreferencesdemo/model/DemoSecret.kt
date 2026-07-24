package com.example.sharedpreferencesdemo.model

data class DemoSecret(
    val username: String,
    val refreshToken: String,
    val accountTier: String,
) {
    fun toDisplayText(): String {
        if (this == EMPTY) {
            return "<empty>"
        }

        return buildString {
            appendLine("username = $username")
            appendLine("refreshToken = $refreshToken")
            append("accountTier = $accountTier")
        }
    }

    companion object {
        val EMPTY = DemoSecret(
            username = "",
            refreshToken = "",
            accountTier = "",
        )

        val SAMPLE = DemoSecret(
            username = "seminar_user",
            refreshToken = "DEMO_REFRESH_TOKEN_7F91A2",
            accountTier = "FREE",
        )
    }
}


enum class StorageMode(
    val title: String,
    val description: String,
) {
    SHARED_PREFERENCES(
        title = "1. SharedPreferences",
        description = "Plain-text XML, no default encryption.",
    ),

    PLAIN_DATASTORE(
        title = "2. Plain DataStore",
        description = "Async and transactional, but not self-encrypting.",
    ),

    ENCRYPTED_DATASTORE(
        title = "3. Encrypted DataStore",
        description = "AeadSerializer + Tink AEAD + Android Keystore.",
    ),
}

data class InspectionResult(
    val relativePath: String,
    val fileSizeBytes: Long,
    val tokenVisible: Boolean,
    val rawPreview: String,
)