package com.example.config

import com.example.BuildConfig

object BackendConfig {
    const val TRUSTED_FIREBASE_PROJECT_ID = "gen-lang-client-0598048525"

    private const val URL_PLACEHOLDER = "YOUR_PROJECT_REF"
    private const val KEY_PLACEHOLDER = "YOUR_SUPABASE_PUBLISHABLE_KEY"
    private const val CLAIM_PLACEHOLDER = "YOUR_SUPABASE_CLAIM_FUNCTION_URL"

    val supabaseUrl: String
        get() = readBuildConfigString("SUPABASE_URL").trim().trimEnd('/')

    val supabasePublishableKey: String
        get() = readBuildConfigString("SUPABASE_PUBLISHABLE_KEY").trim()

    val firebaseClaimFunctionUrl: String
        get() = readBuildConfigString("SUPABASE_FIREBASE_CLAIM_FUNCTION_URL")
            .trim()
            .takeIf { it.startsWith("https://") && !it.contains(CLAIM_PLACEHOLDER, ignoreCase = true) }
            .orEmpty()

    private const val ADMIN_USER_PLACEHOLDER = "YOUR_SUPER_ADMIN_USERNAME"
    private const val ADMIN_PASS_PLACEHOLDER = "YOUR_SUPER_ADMIN_PASSWORD"

    val superAdminUsername: String
        get() = readBuildConfigString("SUPER_ADMIN_USERNAME")
            .trim()
            .takeUnless { it.equals(ADMIN_USER_PLACEHOLDER, ignoreCase = true) }
            .orEmpty()

    val superAdminPassword: String
        get() = readBuildConfigString("SUPER_ADMIN_PASSWORD")
            .takeUnless { it.trim().equals(ADMIN_PASS_PLACEHOLDER, ignoreCase = true) }
            .orEmpty()

    val hasConfiguredAdminSecret: Boolean
        get() = superAdminUsername.isNotBlank() && superAdminPassword.length >= 6

    val isSupabaseConfigured: Boolean
        get() {
            val url = supabaseUrl
            val key = supabasePublishableKey
            return url.startsWith("https://") &&
                !url.contains(URL_PLACEHOLDER, ignoreCase = true) &&
                key.isNotBlank() &&
                !key.contains(KEY_PLACEHOLDER, ignoreCase = true)
        }

    fun realtimeWebSocketUrl(urlOverride: String = supabaseUrl, keyOverride: String = supabasePublishableKey): String {
        val wsBase = urlOverride
            .trim()
            .trimEnd('/')
            .replaceFirst("https://", "wss://")
            .replaceFirst("http://", "ws://")
        return "$wsBase/realtime/v1/websocket?apikey=$keyOverride&vsn=1.0.0"
    }

    private fun readBuildConfigString(fieldName: String): String {
        return try {
            val field = BuildConfig::class.java.getField(fieldName)
            (field.get(null) as? String).orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}
