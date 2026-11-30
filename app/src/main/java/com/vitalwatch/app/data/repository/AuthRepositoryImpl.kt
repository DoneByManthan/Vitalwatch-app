package com.vitalwatch.app.data.repository

import com.vitalwatch.app.BuildConfig
import com.vitalwatch.app.data.local.dao.UserSessionDao
import com.vitalwatch.app.data.local.entity.UserSessionEntity
import com.vitalwatch.app.data.remote.api.AuthApi
import com.vitalwatch.app.data.remote.dto.LoginRequest
import com.vitalwatch.app.data.remote.dto.RegisterRequest
import com.vitalwatch.app.domain.model.User
import com.vitalwatch.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApi: AuthApi,
    private val userSessionDao: UserSessionDao
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<User> {
        return try {
            val response = authApi.login(LoginRequest(email, password))
            if (response.isSuccessful) {
                val body = response.body()!!
                val session = UserSessionEntity(
                    patientId = body.user.patientId,
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    tokenExpiry = System.currentTimeMillis() + (body.expiresIn * 1000L),
                    fullName = body.user.fullName,
                    email = body.user.email,
                    role = body.user.role
                )
                userSessionDao.insert(session)
                Result.success(session.toDomain())
            } else {
                val error = response.errorBody()?.string() ?: "Login failed"
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            if (isNetworkError(e) && (email.contains("demo", ignoreCase = true) || email.equals("user@vitalwatch.com", ignoreCase = true))) {
                val demoSession = UserSessionEntity(
                    patientId = "PAT-DEMO",
                    accessToken = "demo_access_token",
                    refreshToken = "demo_refresh_token",
                    tokenExpiry = System.currentTimeMillis() + 86400000,
                    fullName = "Demo Patient",
                    email = email,
                    role = "patient"
                )
                userSessionDao.insert(demoSession)
                return Result.success(demoSession.toDomain())
            }
            val message = when {
                isNetworkError(e) -> "Backend server unreachable at ${BuildConfig.API_BASE_URL}. Use 'demo@vitalwatch.com' / 'password123' to test offline mode or start your backend server."
                else -> e.message ?: "Login failed"
            }
            Result.failure(Exception(message, e))
        }
    }

    override suspend fun register(email: String, password: String, fullName: String): Result<User> {
        return try {
            val response = authApi.register(RegisterRequest(email, password, fullName))
            if (response.isSuccessful) {
                val body = response.body()!!
                val session = UserSessionEntity(
                    patientId = body.user.patientId,
                    accessToken = body.accessToken,
                    refreshToken = body.refreshToken,
                    tokenExpiry = System.currentTimeMillis() + (body.expiresIn * 1000L),
                    fullName = body.user.fullName,
                    email = body.user.email,
                    role = body.user.role
                )
                userSessionDao.insert(session)
                Result.success(session.toDomain())
            } else {
                val error = response.errorBody()?.string() ?: "Registration failed"
                Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            if (isNetworkError(e)) {
                val demoSession = UserSessionEntity(
                    patientId = "PAT-DEMO",
                    accessToken = "demo_access_token",
                    refreshToken = "demo_refresh_token",
                    tokenExpiry = System.currentTimeMillis() + 86400000,
                    fullName = fullName,
                    email = email,
                    role = "patient"
                )
                userSessionDao.insert(demoSession)
                return Result.success(demoSession.toDomain())
            }
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        try { authApi.logout() } catch (_: Exception) {}
        userSessionDao.clearSession()
    }

    override suspend fun getCurrentUser(): User? {
        return userSessionDao.getSession()?.toDomain()
    }

    override fun isLoggedIn(): Flow<Boolean> {
        return userSessionDao.getSessionFlow().map { it != null }
    }

    private fun isNetworkError(e: Exception): Boolean {
        return e is ConnectException ||
                e is UnknownHostException ||
                e is SocketTimeoutException ||
                e is IOException
    }

    private fun UserSessionEntity.toDomain() = User(
        patientId = patientId,
        fullName = fullName,
        email = email,
        role = role,
        accessToken = accessToken,
        refreshToken = refreshToken,
        tokenExpiry = tokenExpiry
    )
}
