package com.vitalwatch.app.data.remote.interceptor

import com.vitalwatch.app.data.local.dao.UserSessionDao
import com.vitalwatch.app.data.remote.dto.RefreshRequest
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class TokenRefreshInterceptor @Inject constructor(
    private val userSessionDao: UserSessionDao,
    // Use Provider to avoid circular dependency since AuthApi needs this interceptor
    private val authApiProvider: Provider<retrofit2.Retrofit>
) : Interceptor {

    companion object {
        private const val HTTP_UNAUTHORIZED = 401
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)

        if (response.code == HTTP_UNAUTHORIZED) {
            response.close()
            val refreshed = tryRefreshTokenSync()
            if (refreshed) {
                val newToken = userSessionDao.getSessionSync()?.accessToken
                val newRequest = request.newBuilder()
                    .header("Authorization", "Bearer $newToken")
                    .build()
                return chain.proceed(newRequest)
            }
        }
        return response
    }

    private fun tryRefreshTokenSync(): Boolean {
        return try {
            val session = userSessionDao.getSessionSync() ?: return false
            val retrofit = authApiProvider.get()
            val authApi = retrofit.create(com.vitalwatch.app.data.remote.api.AuthApi::class.java)
            val call = authApi.refreshCall(RefreshRequest(session.refreshToken))
            val result = call.execute()
            if (result.isSuccessful) {
                val body = result.body()!!
                userSessionDao.updateAccessTokenSync(
                    token = body.accessToken,
                    expiry = System.currentTimeMillis() + (body.expiresIn * 1000)
                )
                true
            } else {
                userSessionDao.clearSessionSync()
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
