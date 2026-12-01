package com.example.onespace.data.auth

import com.example.onespace.domain.auth.model.AuthError
import com.example.onespace.domain.auth.model.AuthException
import com.example.onespace.domain.session.MediaConflictRule
import com.example.onespace.domain.session.Section
import com.example.onespace.domain.session.repository.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import com.example.onespace.core.network.ApiException
import com.example.onespace.core.network.api.AuthApi
import com.example.onespace.core.network.api.LoginRequest
import com.example.onespace.core.network.api.OtpRequest
import com.example.onespace.core.network.api.RefreshRequest
import com.example.onespace.core.network.api.TokenDto
import com.example.onespace.core.network.api.VerifyRequest
import com.example.onespace.core.network.fake.FakeApiInterceptor
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Client + fake server together: Retrofit -> OkHttp -> FakeApiInterceptor -> AuthFakeRoute. */
class RemoteAuthRepositoryTest {
    private val prefs = MemoryPreferences()
    private var time = 1_000L
    private val server = AuthFakeRoute { time }
    private var online = true
    private val api: AuthApi = Retrofit.Builder()
        .baseUrl("https://api.test/v1/")
        .client(OkHttpClient.Builder().addInterceptor(FakeApiInterceptor(setOf(server), { online }, 0)).build())
        .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(AuthApi::class.java)
    private val blobs = MemoryBlobs()
    private val tokens = SecureTokenStore(blobs, ReversingCipher)
    private val auth = RemoteAuthRepository(api, prefs, tokens)

    @Test fun tokensArePersistedOnlyAsCiphertext() = runBlocking {
        assertTrue(auth.signInWithPassword("a@example.com", "secret1").isSuccess)
        val stored = blobs.values.values.joinToString()
        val access = tokens.accessToken()!!
        assertFalse(stored.contains(access))
        assertEquals(access, SecureTokenStore(blobs, ReversingCipher).accessToken())
        auth.signOut()
        assertNull(tokens.accessToken())
        assertTrue(blobs.values.isEmpty())
    }

    @Test fun shortPasswordIsWeakAndOfflineIsUnavailable() = runBlocking {
        assertEquals(AuthError.WEAK_PASSWORD, error(auth.signInWithPassword("a@example.com", "123")))
        online = false
        assertEquals(AuthError.UNAVAILABLE, error(auth.signInWithPassword("a@example.com", "secret1")))
        assertFalse(auth.session.first().hasAccess)
    }

    /** The real /auth/login answers 401 for a wrong password; the UI must say so, not "offline". */
    @Test fun wrongPasswordIsReportedAsSuch() = runBlocking {
        val refusing = object : AuthApi {
            override suspend fun requestOtp(body: OtpRequest) = Unit
            override suspend fun verify(body: VerifyRequest): TokenDto =
                throw ApiException(401, "UNAUTHORIZED", "Sai mật khẩu")
            override suspend fun login(body: LoginRequest): TokenDto =
                throw ApiException(401, "UNAUTHORIZED", "Sai mật khẩu")
            override suspend fun refresh(body: RefreshRequest): TokenDto =
                throw ApiException(401, "UNAUTHORIZED", "Phiên đăng nhập đã hết hạn")
            override suspend fun logout() = Unit
        }
        val repository = RemoteAuthRepository(refusing, prefs, tokens)
        assertEquals(AuthError.WRONG_PASSWORD, error(repository.signInWithPassword("a@example.com", "secret2")))
    }

    @Test fun correctCodeCreatesPersistedSessionAndCannotBeReused() = runBlocking {
        auth.requestCode("a@example.com")
        assertTrue(auth.verifyCode("a@example.com", "123456").isSuccess)
        assertEquals("a@example.com", auth.session.first().email)
        assertFalse(auth.session.first().isGuest)
        assertEquals(AuthError.CODE_EXPIRED, error(auth.verifyCode("a@example.com", "123456")))
    }

    @Test fun incorrectCodeAndAnotherEmailNeverAuthenticate() = runBlocking {
        auth.requestCode("a@example.com")
        assertEquals(AuthError.INVALID_CODE, error(auth.verifyCode("b@example.com", "123456")))
        assertEquals(AuthError.INVALID_CODE, error(auth.verifyCode("a@example.com", "000000")))
        assertFalse(auth.session.first().hasAccess)
    }

    @Test fun expiredCodeRequiresResend() = runBlocking {
        auth.requestCode("a@example.com")
        time += 300_000
        assertEquals(AuthError.CODE_EXPIRED, error(auth.verifyCode("a@example.com", "123456")))
        auth.requestCode("a@example.com")
        assertTrue(auth.verifyCode("a@example.com", "123456").isSuccess)
    }

    @Test fun fiveWrongAttemptsBlockTheChallengeUntilResent() = runBlocking {
        auth.requestCode("a@example.com")
        repeat(5) { auth.verifyCode("a@example.com", "000000") }
        assertEquals(AuthError.TOO_MANY_ATTEMPTS, error(auth.verifyCode("a@example.com", "123456")))
        auth.requestCode("a@example.com")
        assertTrue(auth.verifyCode("a@example.com", "123456").isSuccess)
    }

    @Test fun guestRestoresAcrossRepositoryInstancesAndSignOutRemovesAccess() = runBlocking {
        auth.continueAsGuest()
        val restored = RemoteAuthRepository(api, prefs, tokens)
        assertTrue(restored.session.first().isGuest)
        assertTrue(restored.session.first().hasAccess)
        restored.signOut()
        assertFalse(auth.session.first().hasAccess)
        assertTrue(prefs.preferences.value.onboarded)
        assertEquals(setOf("Công nghệ"), prefs.preferences.value.selectedTopics)
    }

    private fun error(result: Result<Unit>) = (result.exceptionOrNull() as AuthException).reason

    private class MemoryBlobs : BlobStore {
        val values = mutableMapOf<String, String>()
        override fun read(key: String) = values[key]
        override fun write(key: String, value: String?) {
            if (value == null) values.remove(key) else values[key] = value
        }
    }

    /** Stand-in for the Keystore cipher (unavailable on the JVM): reversible but never plain text. */
    private object ReversingCipher : TokenCipher {
        override fun encrypt(plain: String) = "enc:" + plain.reversed()
        override fun decrypt(blob: String) = blob.removePrefix("enc:").reversed()
    }

    private class MemoryPreferences : SessionPreferencesRepository {
        override val preferences = MutableStateFlow(
            SessionPreferences(onboarded = true, selectedTopics = setOf("Công nghệ"))
        )
        override suspend fun setVideoConflictChoice(pauseMusic: Boolean?) = Unit
        override suspend fun setAuthSession(email: String?, guest: Boolean) {
            preferences.value = preferences.value.copy(authEmail = email, guestMode = guest)
        }
        override suspend fun setLastSection(section: Section) = Unit
        override suspend fun setLastTrackId(trackId: String?) = Unit
        override suspend fun setConflictRule(rule: MediaConflictRule?) = Unit
        override suspend fun setDataSaver(enabled: Boolean) = Unit
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setOnboarded(done: Boolean) = Unit
        override suspend fun setSelectedTopics(topics: Set<String>) = Unit
        override suspend fun setFavoriteTrackIds(ids: Set<String>) = Unit
        override suspend fun setLanguage(language: Language) = Unit
        override suspend fun setAvatar(emoji: String?) = Unit
        override suspend fun setAvatarFrame(frameId: String) = Unit
        override suspend fun setSimulateOffline(enabled: Boolean) = Unit
        override suspend fun setNotificationsEnabled(enabled: Boolean) = Unit
        override suspend fun setStreakReminder(enabled: Boolean) = Unit
        override suspend fun setQuietHours(enabled: Boolean) = Unit
        override suspend fun setGameSoundVolume(volume: Float) = Unit
        override suspend fun setReadingPosition(articleId: String, index: Int, offset: Int) = Unit
    }
}
