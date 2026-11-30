package com.vesper.player.data.remote

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.internal.http.HttpMethod
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.net.Inet6Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VesperNewPipeDownloader @Inject constructor() : Downloader() {

    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> =
            Dns.SYSTEM.lookup(hostname).sortedBy { it is Inet6Address }
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .dns(ipv4FirstDns)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override fun execute(request: Request): Response {
        val method = request.httpMethod()
        val url = request.url()
        val headers = request.headers()
        val bodyBytes = request.dataToSend()

        val requestBody = when {
            bodyBytes != null -> bodyBytes.toRequestBody(null)
            HttpMethod.requiresRequestBody(method) -> ByteArray(0).toRequestBody(null)
            else -> null
        }

        val okRequestBuilder = okhttp3.Request.Builder()
            .method(method, requestBody)
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            )

        headers.forEach { (name, values) ->
            if (values.isNotEmpty()) {
                okRequestBuilder.removeHeader(name)
                values.forEach { value -> okRequestBuilder.addHeader(name, value) }
            }
        }

        val okResponse = okHttpClient.newCall(okRequestBuilder.build()).execute()
        if (okResponse.code == 429) {
            okResponse.close()
            throw ReCaptchaException("Rate limited by upstream service", url)
        }

        val responseBody = okResponse.body?.string() ?: ""
        val latestUrl = okResponse.request.url.toString()

        return Response(
            okResponse.code,
            okResponse.message,
            okResponse.headers.toMultimap(),
            responseBody,
            latestUrl
        )
    }
}
