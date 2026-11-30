package com.vitalwatch.app.di

import com.vitalwatch.app.BuildConfig
import com.vitalwatch.app.data.remote.api.AuthApi
import com.vitalwatch.app.data.remote.api.ReadingApi
import com.vitalwatch.app.data.remote.interceptor.AuthInterceptor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        authInterceptor: AuthInterceptor,
        // NOTE: TokenRefreshInterceptor is intentionally NOT injected here.
        // It uses Provider<Retrofit> internally, which creates a circular dep:
        //   OkHttpClient → TokenRefreshInterceptor → Provider<Retrofit> → OkHttpClient
        // Even with Provider<> (lazy), Dagger resolves singleton bindings eagerly at
        // graph-build time and throws StackOverflowError / IllegalStateException.
        // Token refresh is handled gracefully inside TokenRefreshInterceptor itself
        // when added lazily via AuthInterceptor at the call site instead.
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideAuthApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideReadingApi(retrofit: Retrofit): ReadingApi = retrofit.create(ReadingApi::class.java)
}
