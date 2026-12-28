package com.prydwen.genshin.offline.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed class FetchResult {
    data class Success(val html: String, val finalUrl: String) : FetchResult()
    data class VerificationRequired(val url: String, val statusCode: Int, val reason: String) : FetchResult()
    data class Error(val message: String, val cause: Throwable? = null) : FetchResult()
}

class PrydwenNetworkClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchPage(url: String): FetchResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
            .header(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"
            )
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cache-Control", "no-cache")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val cfMitigated = response.header("cf-mitigated").orEmpty()

                if (isChallengeResponse(response.code, cfMitigated, body)) {
                    return@withContext FetchResult.VerificationRequired(
                        url = url,
                        statusCode = response.code,
                        reason = "Prydwen requested browser verification (HTTP ${response.code}). Open it in Browser View to verify manually and save the page offline."
                    )
                }

                if (!response.isSuccessful) {
                    return@withContext FetchResult.Error(
                        message = "HTTP ${response.code}: ${response.message.ifBlank { "Request failed" }}"
                    )
                }

                if (body.isBlank()) {
                    return@withContext FetchResult.Error("Received empty response from Prydwen.")
                }

                FetchResult.Success(html = body, finalUrl = response.request.url.toString())
            }
        } catch (e: IOException) {
            FetchResult.Error(
                message = e.localizedMessage ?: "Network error while contacting Prydwen.",
                cause = e
            )
        }
    }

    private fun isChallengeResponse(code: Int, cfMitigated: String, body: String): Boolean {
        if (cfMitigated.equals("challenge", ignoreCase = true)) return true
        if (code == 403 || code == 503) {
            val lower = body.lowercase()
            if (lower.contains("challenges.cloudflare.com") ||
                lower.contains("cf-turnstile") ||
                lower.contains("just a moment...") ||
                lower.contains("checking your browser")
            ) {
                return true
            }
        }
        return false
    }

    companion object {
        const val TIER_LIST_URL = "https://www.prydwen.gg/genshin-impact/tier-list"
        fun characterUrl(slug: String): String =
            "https://www.prydwen.gg/genshin-impact/characters/$slug"
    }
}
