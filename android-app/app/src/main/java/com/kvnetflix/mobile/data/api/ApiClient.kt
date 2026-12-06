package com.kvnetflix.mobile.data.api

import android.content.Context
import com.kvnetflix.mobile.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    private var appContext: Context? = null

    fun init(context: Context) {
        synchronized(this) {
            if (appContext == null) {
                appContext = context.applicationContext
                _okHttpClient = null
                _api = null
            }
        }
    }

    private var _baseUrl: String = "http://your-nas-ip:8000/"

    var baseUrl: String
        get() = _baseUrl
        set(value) {
            val normalized = if (value.endsWith("/")) value else "$value/"
            synchronized(this) {
                if (_baseUrl != normalized) {
                    _baseUrl = normalized
                    _api = null
                    com.kvnetflix.mobile.data.repository.MovieCache.clear()
                }
            }
        }

    private var _authToken: String? = null
    var authToken: String?
        get() = _authToken
        set(value) {
            synchronized(this) {
                if (_authToken != value) {
                    _authToken = value
                    _api = null
                }
            }
        }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val authInterceptor = Interceptor { chain ->
        val original = chain.request()
        val requestBuilder = original.newBuilder()
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
            )

        _authToken?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }

        chain.proceed(requestBuilder.build())
    }

    @Volatile
    private var _okHttpClient: OkHttpClient? = null

    @Volatile
    private var _streamOkHttpClient: OkHttpClient? = null

    val okHttpClient: OkHttpClient
        get() = buildOrGetOkHttpClient()

    /**
     * Dedicated HTTP client sharing the main connection pool and dispatcher,
     * with aggressive connect timeout and retry-on-connection-failure for media segments/manifests.
     */
    val streamOkHttpClient: OkHttpClient
        get() = _streamOkHttpClient ?: synchronized(this) {
            _streamOkHttpClient ?: buildOrGetOkHttpClient().newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .build()
                .also { _streamOkHttpClient = it }
        }

    private fun buildOrGetOkHttpClient(): OkHttpClient {
        _okHttpClient?.let { return it }
        return synchronized(this) {
            _okHttpClient ?: OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
                .dispatcher(
                    Dispatcher().apply {
                        maxRequests = 48
                        maxRequestsPerHost = 16
                    }
                )
                .apply {
                    appContext?.let {
                        cache(Cache(it.cacheDir.resolve("http_cache"), 25L * 1024 * 1024))
                    }
                }
                .addInterceptor(authInterceptor)
                .apply {
                    if (BuildConfig.DEBUG) {
                        addInterceptor(
                            HttpLoggingInterceptor().apply {
                                level = HttpLoggingInterceptor.Level.BASIC
                            }
                        )
                    }
                }
                .build()
                .also { _okHttpClient = it }
        }
    }

    private var _api: StreamFlowApi? = null

    val api: StreamFlowApi
        get() {
            return synchronized(this) {
                if (_api == null) {
                    _api = Retrofit.Builder()
                        .baseUrl(_baseUrl)
                        .client(buildOrGetOkHttpClient())
                        .addConverterFactory(MoshiConverterFactory.create(moshi))
                        .build()
                        .create(StreamFlowApi::class.java)
                }
                _api!!
            }
        }

    fun imageProxyUrl(url: String, width: Int = 400): String {
        val base = _baseUrl.removeSuffix("/")
        return "$base/api/images/proxy?url=${java.net.URLEncoder.encode(url, "UTF-8")}&width=$width"
    }
}
