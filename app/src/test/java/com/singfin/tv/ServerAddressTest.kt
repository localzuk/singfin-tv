package com.singfin.tv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerAddressTest {
    private fun check(input: String, expected: String) = assertEquals(expected, ServerAddress.parse(input))

    @Test fun addsSchemeAndDefaultPort() = check("192.168.1.50", "http://192.168.1.50:3967")
    @Test fun keepsTypedPort() = check(" 192.168.1.50:8080 ", "http://192.168.1.50:8080")
    @Test fun dropsPagePath() = check("http://192.168.1.50:3967/tv", "http://192.168.1.50:3967")
    @Test fun dropsPathWithoutScheme() = check("karaoke.local/tv", "http://karaoke.local:3967")
    @Test fun fullUrlKeepsItsOwnDefaultPort() = check("https://Karaoke.example.com/", "https://karaoke.example.com")
    @Test fun rejectsNonsense() {
        listOf("", "   ", "http://", "ftp://host", "host:99999", "host:abc", "???").forEach {
            assertNull(it, ServerAddress.parse(it))
        }
    }
}
