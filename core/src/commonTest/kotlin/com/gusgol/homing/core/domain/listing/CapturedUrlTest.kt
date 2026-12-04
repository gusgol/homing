package com.gusgol.homing.core.domain.listing

import com.gusgol.homing.core.domain.FieldError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class CapturedUrlTest {
    private fun valid(text: String) = assertIs<CapturedUrl.Result.Valid>(CapturedUrl.parse(text)).url

    private fun error(text: String) = assertIs<CapturedUrl.Result.Invalid>(CapturedUrl.parse(text)).error

    @Test
    fun findsTheLinkInsideASharedMessage() {
        val url = valid("Olha esse apartamento: https://www.imoveis.example.test/apto/123?ref=app.")
        assertEquals("https://www.imoveis.example.test/apto/123?ref=app", url.url)
        assertEquals("imoveis.example.test", url.host)
    }

    @Test
    fun keepsTheSchemeLowercaseAndAcceptsDefaultPorts() {
        assertEquals("https://Example.test:443/a", valid("HTTPS://Example.test:443/a").url)
        assertEquals("example.test", valid("http://example.test:80").host)
    }

    @Test
    fun rejectsTextWithoutALink() {
        assertEquals(FieldError.Required, error("  "))
        assertEquals(FieldError.InvalidUrl, error("apartamento no centro"))
        assertEquals(FieldError.InvalidUrl, error("ftp://example.test/file"))
    }

    @Test
    fun rejectsLinksThatCannotBePublicPages() {
        listOf(
            "http://localhost/x",
            "http://printer.local/x",
            "http://metadata.google.internal/computeMetadata",
            "http://127.0.0.1/x",
            "http://10.0.0.1/x",
            "http://[::1]/x",
            "https://user:pass@example.test/x",
            "https://example.test:8080/x",
            "http://intranet/x",
        ).forEach { assertEquals(FieldError.UnsupportedUrl, error(it), it) }
    }

    @Test
    fun rejectsOverlongLinks() {
        assertEquals(FieldError.TooLong, error("https://example.test/" + "a".repeat(CapturedUrl.MAX_LENGTH)))
    }
}
