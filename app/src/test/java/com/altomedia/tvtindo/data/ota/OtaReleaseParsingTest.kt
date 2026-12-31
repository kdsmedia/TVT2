package com.altomedia.tvtindo.data.ota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Payload diambil dari bentuk asli respons GitHub `GET /repos/{owner}/{repo}/releases/latest`. */
class OtaReleaseParsingTest {

    @Test
    fun `memilih asset apk dan membaca tag serta catatan rilis`() {
        val body = """
            {
              "tag_name": "v1.2.3",
              "name": "TVT v1.2.3",
              "body": "  - Perbaikan navigasi D-Pad\n  - Banner kustom  ",
              "assets": [
                {
                  "name": "TVT-v1.2.3.aab",
                  "browser_download_url": "https://github.com/kdsmedia/TVT2/releases/download/v1.2.3/TVT-v1.2.3.aab"
                },
                {
                  "name": "TVT-v1.2.3.apk",
                  "browser_download_url": "https://github.com/kdsmedia/TVT2/releases/download/v1.2.3/TVT-v1.2.3.apk"
                }
              ]
            }
        """.trimIndent()

        val release = parseRelease(body)

        assertEquals("1.2.3", release?.version)
        assertEquals("- Perbaikan navigasi D-Pad\n  - Banner kustom", release?.notes)
        assertEquals(
            "https://github.com/kdsmedia/TVT2/releases/download/v1.2.3/TVT-v1.2.3.apk",
            release?.apkUrl
        )
    }

    @Test
    fun `asset apk berhuruf besar tetap dikenali`() {
        val body = """
            {
              "tag_name": "v2.0.0",
              "body": "",
              "assets": [
                { "name": "TVT-V2.0.0.APK", "browser_download_url": "https://example.com/tvt.apk" }
              ]
            }
        """.trimIndent()

        assertEquals("https://example.com/tvt.apk", parseRelease(body)?.apkUrl)
    }

    @Test
    fun `tanpa asset apk tidak ada pembaruan`() {
        val body = """
            {
              "tag_name": "v2.0.0",
              "body": "hanya catatan",
              "assets": [
                { "name": "source.zip", "browser_download_url": "https://example.com/src.zip" }
              ]
            }
        """.trimIndent()

        assertNull(parseRelease(body))
    }

    @Test
    fun `tag kosong diabaikan`() {
        val body = """
            { "tag_name": "  ", "assets": [ { "name": "a.apk", "browser_download_url": "https://e/a.apk" } ] }
        """.trimIndent()

        assertNull(parseRelease(body))
    }

    @Test
    fun `json rusak tidak membuat crash`() {
        assertNull(parseRelease("not json at all"))
        assertNull(parseRelease("{}"))
    }

    @Test
    fun `respons 404 github diabaikan`() {
        val body = """{"message":"Not Found","status":"404"}"""
        assertNull(parseRelease(body))
    }
}
