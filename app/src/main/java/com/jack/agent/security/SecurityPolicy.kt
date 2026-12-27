package com.jack.agent.security

import com.jack.agent.model.UiNodeSnapshot

/**
 * On-device safety boundary.
 * Blocks sensitive financial/auth screens, password fields, CAPTCHAs, and scrubs
 * secrets before anything is stored in local Room memory or sent to the backend.
 */
object SecurityPolicy {

    private val BLOCKED_PACKAGE_PREFIXES = listOf(
        "com.samsung.android.spay",
        "com.samsung.android.samsungpass",
        "com.google.android.apps.walletnfcrel",
        "com.google.android.apps.authenticator",
        "com.authy.authy",
        "com.safaricom.mpesa",
        "com.paypal.android",
        "com.chase",
        "com.kcb",
        "ke.co.equity",
        "com.android.vending.billing",
        "com.1password",
        "com.lastpass",
        "com.bitwarden"
    )

    private val BLOCKED_PACKAGE_KEYWORDS = listOf(
        "bank", "wallet", "mpesa", "pay", "billing", "authenticator", "password", "keychain", "vault"
    )

    private val SENSITIVE_SCREEN_PHRASES = listOf(
        "verify you are human",
        "i'm not a robot",
        "recaptcha",
        "captcha",
        "enter your pin",
        "enter otp",
        "one-time password",
        "confirm payment",
        "send money",
        "bank transfer",
        "cvv",
        "card number"
    )

    private val SECRET_VALUE_PATTERNS = listOf(
        Regex("""\b(?:\d[ -]*?){13,19}\b"""),                  // Possible payment card numbers
        Regex("""sk-[A-Za-z0-9_-]{20,}"""),                    // API keys
        Regex("""AIza[0-9A-Za-z\-_]{25,}"""),                  // Google API keys
        Regex("""(password|passcode|pin|otp)\s*[:=]\s*\S+""", RegexOption.IGNORE_CASE),
        Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----""")
    )

    fun evaluateProtectedScreen(packageName: String, nodes: List<UiNodeSnapshot>): String? {
        val pkg = packageName.lowercase()
        if (BLOCKED_PACKAGE_PREFIXES.any { pkg.startsWith(it) }) {
            return "Protected financial or authentication app ($packageName)."
        }
        if (BLOCKED_PACKAGE_KEYWORDS.any { pkg.contains(it) }) {
            return "Potentially sensitive financial or credential app ($packageName)."
        }
        if (nodes.any { it.isPassword }) {
            return "Password input field detected on screen."
        }
        val combinedText = nodes.joinToString(" ") { "${it.text} ${it.contentDescription}" }.lowercase()
        val matchedPhrase = SENSITIVE_SCREEN_PHRASES.firstOrNull { combinedText.contains(it) }
        if (matchedPhrase != null) {
            return "Protected confirmation or verification screen detected ($matchedPhrase)."
        }
        return null
    }

    fun containsPossibleSecret(text: String): Boolean {
        return SECRET_VALUE_PATTERNS.any { it.containsMatchIn(text) }
    }

    fun redactNodeText(node: UiNodeSnapshot): UiNodeSnapshot {
        if (node.isPassword) {
            return node.copy(text = "[PASSWORD_FIELD_HIDDEN]")
        }
        if (containsPossibleSecret(node.text)) {
            return node.copy(text = "[SENSITIVE_TEXT_REDACTED]")
        }
        return node
    }

    fun sanitizeForMemory(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (containsPossibleSecret(trimmed)) return null
        return trimmed.take(500)
    }

    fun isSafeWebUrl(url: String): Boolean {
        val normalized = url.trim().lowercase()
        return normalized.startsWith("https://") || normalized.startsWith("http://")
    }
}
