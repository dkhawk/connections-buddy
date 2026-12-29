package com.example.connectionsbuddy.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * Native iOS implementation of [ExternalActions] opening web search queries in Safari.
 */
class IosExternalActions : ExternalActions {
    override fun openWebSearch(query: String) {
        val encoded = encodeQueryComponent(query)
        val url = NSURL.URLWithString("https://www.google.com/search?q=$encoded") ?: return
        UIApplication.sharedApplication.openURL(
            url = url,
            options = emptyMap<Any?, Any?>(),
            completionHandler = null
        )
    }

    override fun openConnectionsGame() {
        // Opens the NYT Games app via Universal Links when installed, or Safari otherwise.
        val url = NSURL.URLWithString(ExternalActions.NYT_CONNECTIONS_URL) ?: return
        UIApplication.sharedApplication.openURL(
            url = url,
            options = emptyMap<Any?, Any?>(),
            completionHandler = null
        )
    }

    private fun encodeQueryComponent(value: String): String = buildString {
        value.encodeToByteArray().forEach { byte ->
            val ch = byte.toInt() and 0xFF
            val isUnreserved = ch in 'A'.code..'Z'.code ||
                ch in 'a'.code..'z'.code ||
                ch in '0'.code..'9'.code ||
                ch == '-'.code || ch == '_'.code || ch == '.'.code || ch == '~'.code
            when {
                isUnreserved -> append(ch.toChar())
                ch == ' '.code -> append('+')
                else -> {
                    append('%')
                    append(ch.toString(16).uppercase().padStart(2, '0'))
                }
            }
        }
    }
}
