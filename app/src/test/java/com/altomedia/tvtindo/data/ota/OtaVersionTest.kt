package com.altomedia.tvtindo.data.ota

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaVersionTest {

    @Test
    fun `patch lebih tinggi terdeteksi`() {
        assertTrue(isNewerVersion("1.0.1", "1.0.0"))
    }

    @Test
    fun `versi sama bukan pembaruan`() {
        assertFalse(isNewerVersion("1.0.0", "1.0.0"))
    }

    @Test
    fun `awalan v diabaikan`() {
        assertTrue(isNewerVersion("v1.2.0", "1.1.9"))
        assertFalse(isNewerVersion("v1.0.0", "1.0.0"))
    }

    @Test
    fun `perbandingan numerik bukan leksikografis`() {
        assertTrue(isNewerVersion("1.10.0", "1.9.0"))
    }

    @Test
    fun `segmen versi yang lebih pendek dianggap nol`() {
        assertTrue(isNewerVersion("2", "1.9.9"))
        assertFalse(isNewerVersion("1.0", "1.0.0"))
    }

    @Test
    fun `versi lokal lebih tinggi tidak memicu pembaruan`() {
        assertFalse(isNewerVersion("0.9.9", "1.0.0"))
    }

    @Test
    fun `sufiks pra-rilis diabaikan`() {
        assertFalse(isNewerVersion("1.0.0-beta1", "1.0.0"))
    }
}
