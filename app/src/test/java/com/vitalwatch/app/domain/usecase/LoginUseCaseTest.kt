package com.vitalwatch.app.domain.usecase

import com.vitalwatch.app.domain.model.User
import com.vitalwatch.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class LoginUseCaseTest {

    private lateinit var fakeAuthRepository: FakeAuthRepository
    private lateinit var loginUseCase: LoginUseCase

    @Before
    fun setUp() {
        fakeAuthRepository = FakeAuthRepository()
        loginUseCase = LoginUseCase(fakeAuthRepository)
    }

    @Test
    fun `login with blank email returns failure`() = runBlocking {
        val result = loginUseCase("", "password123")
        assertTrue(result.isFailure)
        assertEquals("Email is required", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login with short password returns failure`() = runBlocking {
        val result = loginUseCase("test@example.com", "123")
        assertTrue(result.isFailure)
        assertEquals("Password must be at least 6 characters", result.exceptionOrNull()?.message)
    }

    @Test
    fun `login with valid credentials returns success`() = runBlocking {
        val result = loginUseCase("user@vitalwatch.com", "password123")
        assertTrue(result.isSuccess)
        val user = result.getOrNull()
        assertNotNull(user)
        assertEquals("user@vitalwatch.com", user?.email)
    }

    @Test
    fun `login with incorrect credentials returns failure`() = runBlocking {
        val result = loginUseCase("user@vitalwatch.com", "wrongpassword")
        assertTrue(result.isFailure)
        assertEquals("Invalid email or password", result.exceptionOrNull()?.message)
    }

    private class FakeAuthRepository : AuthRepository {
        override suspend fun login(email: String, password: String): Result<User> {
            return if (email == "user@vitalwatch.com" && password == "password123") {
                Result.success(
                    User(
                        patientId = "PAT-101",
                        fullName = "Test User",
                        email = email,
                        role = "patient",
                        accessToken = "mock_access_token",
                        refreshToken = "mock_refresh_token",
                        tokenExpiry = System.currentTimeMillis() + 3600000
                    )
                )
            } else {
                Result.failure(Exception("Invalid email or password"))
            }
        }

        override suspend fun register(email: String, password: String, fullName: String): Result<User> {
            return Result.success(
                User(
                    patientId = "PAT-102",
                    fullName = fullName,
                    email = email,
                    role = "patient",
                    accessToken = "mock_access_token",
                    refreshToken = "mock_refresh_token",
                    tokenExpiry = System.currentTimeMillis() + 3600000
                )
            )
        }

        override suspend fun logout() {}
        override suspend fun getCurrentUser(): User? = null
        override fun isLoggedIn(): Flow<Boolean> = flowOf(false)
    }
}
