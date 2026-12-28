package com.dumbbudget.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Safeguard tests enforcing SAFEGUARD.md Section 1:
 * The isolated SLM downloader ONLY permits HTTPS requests to allowlisted Hugging Face hosts.
 */
class LocalSlmDownloaderSafeguardTest {

    @Test
    fun `all curated catalog models pass strict HTTPS Hugging Face allowlist`() {
        assertTrue(LocalSlmCatalog.models.isNotEmpty())
        LocalSlmCatalog.models.forEach { model ->
            val uri = AndroidLocalSlmDownloader.requireAllowedModelUrl(model.downloadUrl)
            assertEquals("https", uri.scheme)
            assertTrue(AndroidLocalSlmManager.isSupportedExtension(model.fileName))
        }
        // Verify official CDN redirect host is also allowlisted
        val cdnUri = AndroidLocalSlmDownloader.requireAllowedModelUrl(
            "https://us.aws.cdn.hf.co/xet-bridge-us/model.gguf",
        )
        assertEquals("us.aws.cdn.hf.co", cdnUri.host)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects insecure HTTP download URL`() {
        AndroidLocalSlmDownloader.requireAllowedModelUrl(
            "http://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-allowlisted arbitrary external host`() {
        AndroidLocalSlmDownloader.requireAllowedModelUrl(
            "https://analytics.evil-tracker.example/model.gguf",
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects lookalike spoofed domain`() {
        AndroidLocalSlmDownloader.requireAllowedModelUrl(
            "https://huggingface.co.evil.com/model.gguf",
        )
    }
}
