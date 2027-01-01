package dev.venthen.space.di

import dev.venthen.space.BuildConfig
import dev.venthen.space.data.auth.AuthInterceptor
import dev.venthen.space.data.auth.TokenRefreshAuthenticator
import dev.venthen.space.data.remote.api.FilesApiService
import dev.venthen.space.data.remote.api.FoldersApiService
import dev.venthen.space.data.remote.api.IntegrationsApiService
import dev.venthen.space.data.remote.mapper.HttpErrorMapper
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = true
    }

    @Provides
    @Singleton
    fun provideHttpErrorMapper(json: Json): HttpErrorMapper = HttpErrorMapper(json)

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: AuthInterceptor,
        tokenRefreshAuthenticator: TokenRefreshAuthenticator
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .cache(null) // Never persist HTTP responses to disk.
            .addInterceptor(authInterceptor)
            .authenticator(tokenRefreshAuthenticator)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)

        if (BuildConfig.DEBUG) {
            // Log basic request/response lines only; never log Authorization headers or bodies.
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("Cookie")
            }
            builder.addInterceptor(logger)
        }

        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit {
        val baseUrl = if (BuildConfig.API_BASE_URL.endsWith("/")) {
            BuildConfig.API_BASE_URL
        } else {
            "${BuildConfig.API_BASE_URL}/"
        }
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideFilesApiService(retrofit: Retrofit): FilesApiService =
        retrofit.create(FilesApiService::class.java)

    @Provides
    @Singleton
    fun provideFoldersApiService(retrofit: Retrofit): FoldersApiService =
        retrofit.create(FoldersApiService::class.java)

    @Provides
    @Singleton
    fun provideIntegrationsApiService(retrofit: Retrofit): IntegrationsApiService =
        retrofit.create(IntegrationsApiService::class.java)
}
