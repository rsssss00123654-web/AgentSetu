package com.phoneuse.model

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.RequestOptions
import com.anthropic.core.http.HttpClient
import com.anthropic.core.http.HttpRequest
import com.anthropic.core.http.HttpResponse
import com.anthropic.core.http.Interceptor
import okio.buffer
import okio.source
import java.util.concurrent.CompletableFuture

/** Apply the same decoded-body limit before the Claude SDK decodes JSON or SSE. */
internal fun agentSetuClaudeClient(key: String, endpoint: String? = null, onDispatch: () -> Unit = {}): AnthropicClient =
    AnthropicOkHttpClient.builder().apiKey(key).maxRetries(0)
        .apply { endpoint?.let { baseUrl(it) } }
        .addInterceptor(Interceptor { transport ->
            object : HttpClient {
                override fun execute(request: HttpRequest, requestOptions: RequestOptions): HttpResponse {
                    onDispatch()
                    return limitedClaudeResponse(transport.execute(request, requestOptions.toBuilder().followRedirects(false).build()))
                }

                override fun executeAsync(request: HttpRequest, requestOptions: RequestOptions): CompletableFuture<HttpResponse> {
                    onDispatch()
                    val original = transport.executeAsync(request, requestOptions.toBuilder().followRedirects(false).build())
                    val wrapped = CompletableFuture<HttpResponse>()
                    original.whenComplete { response, failure ->
                        if (failure != null) wrapped.completeExceptionally(failure)
                        else if (!wrapped.complete(limitedClaudeResponse(response))) response.close()
                    }
                    wrapped.whenComplete { _, _ -> if (wrapped.isCancelled) original.cancel(true) }
                    return wrapped
                }

                override fun close() = transport.close()
            }
        }).build()

private fun limitedClaudeResponse(response: HttpResponse): HttpResponse = object : HttpResponse {
    private val limitedBody by lazy {
        val limit = if (statusCode() in 200..299) 2L * 1024 * 1024 else 16L * 1024
        modelStreamSource(response.body().source().buffer(), limit).inputStream()
    }

    override fun statusCode() = response.statusCode()
    override fun headers() = response.headers()
    override fun body() = limitedBody
    override fun close() = response.close()
}
