package com.heracles.coach.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/** In-memory HttpURLConnection for deterministic offline HTTP client tests. */
class FakeHttpURLConnection(
    url: URL,
    private val status: Int = 200,
    private val reply: String = "{}",
    private val onResponse: (FakeHttpURLConnection) -> Unit = {},
) : HttpURLConnection(url) {
    private val headers = LinkedHashMap<String, String>()
    private val requestBytes = ByteArrayOutputStream()
    private var requestMethodName = "GET"

    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun usingProxy(): Boolean = false

    override fun setRequestMethod(method: String) {
        requestMethodName = method
    }

    override fun getRequestMethod(): String = requestMethodName

    override fun setRequestProperty(key: String, value: String) {
        headers[key] = value
    }

    override fun getRequestProperty(key: String): String? = headers[key]

    override fun getOutputStream(): OutputStream = requestBytes

    override fun getResponseCode(): Int {
        onResponse(this)
        return status
    }

    override fun getInputStream(): InputStream =
        ByteArrayInputStream(reply.toByteArray(Charsets.UTF_8))

    override fun getErrorStream(): InputStream = inputStream

    fun requestBody(): String = requestBytes.toString("UTF-8")
}
