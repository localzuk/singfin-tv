package com.singfin.tv

import java.net.URI

/** Turns whatever was typed into the server's base address, or null if it can't be one. */
object ServerAddress {
    private const val DEFAULT_PORT = 3967

    fun parse(input: String): String? {
        val text = input.filterNot { it.isWhitespace() }
        val hasScheme = text.contains("://")
        val uri = runCatching { URI(if (hasScheme) text else "http://$text") }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase()
        val host = uri.host ?: return null
        if (scheme != "http" && scheme != "https") return null
        if (uri.port > 65535 || uri.port == 0) return null
        // A bare host means the usual port; a full URL is taken as typed
        val port = if (uri.port == -1 && !hasScheme) DEFAULT_PORT else uri.port
        return "$scheme://${host.lowercase()}" + if (port == -1) "" else ":$port"
    }
}
