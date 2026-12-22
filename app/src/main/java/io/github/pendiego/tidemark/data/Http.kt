package io.github.pendiego.tidemark.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal const val HTTP_TIMEOUT_MS = 15_000
internal const val HTTP_USER_AGENT = "tidemark"

internal data class HttpResponse(val code: Int, val body: String)

internal fun httpGet(url: String, vararg headers: Pair<String, String>): HttpResponse {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = HTTP_TIMEOUT_MS
        readTimeout = HTTP_TIMEOUT_MS
        setRequestProperty("User-Agent", HTTP_USER_AGENT)
        headers.forEach { (name, value) -> setRequestProperty(name, value) }
    }
    return connection.readResponse()
}

internal fun httpPost(
    url: String,
    contentType: String,
    body: String,
    vararg headers: Pair<String, String>,
): HttpResponse {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = HTTP_TIMEOUT_MS
        readTimeout = HTTP_TIMEOUT_MS
        doOutput = true
        setRequestProperty("Content-Type", contentType)
        setRequestProperty("User-Agent", HTTP_USER_AGENT)
        headers.forEach { (name, value) -> setRequestProperty(name, value) }
    }
    connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
    return connection.readResponse()
}

internal fun formBody(vararg params: Pair<String, String>): String =
    params.joinToString("&") { (name, value) -> "$name=${URLEncoder.encode(value, "UTF-8")}" }

private fun HttpURLConnection.readResponse(): HttpResponse = try {
    val code = responseCode
    val stream = if (code in 200..299) inputStream else errorStream
    HttpResponse(code, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
} finally {
    disconnect()
}
