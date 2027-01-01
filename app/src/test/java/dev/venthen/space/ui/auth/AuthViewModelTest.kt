package dev.venthen.space.ui.auth

import dev.venthen.space.domain.model.AuthState
import dev.venthen.space.domain.model.AuthUser
import dev.venthen.space.domain.model.OAuthProviderChoice
import dev.venthen.space.domain.model.SpaceError
import dev.venthen.space.domain.model.SpaceResult
import dev.venthen.space.domain.repository.AuthRepository
import dev.venthen.space.domain.usecase.SignInWithGitHubUseCase
import dev.venthen.space.domain.usecase.SignInWithGoogleUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val authRepository = mockk<AuthRepository>()
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.authState } returns MutableStateFlow(AuthState.Unauthenticated)
        viewModel = AuthViewModel(
            signInWithGoogle = SignInWithGoogleUseCase(authRepository),
            signInWithGitHub = SignInWithGitHubUseCase(authRepository)
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `Google sign-in success clears loading and error`() = runTest {
        coEvery { authRepository.signInWithProvider(OAuthProviderChoice.GOOGLE) } returns
            SpaceResult.Success(AuthUser("u1", "Ada", "ada@example.com", null))

        viewModel.onContinueWithGoogle()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        coVerify(exactly = 1) { authRepository.signInWithProvider(OAuthProviderChoice.GOOGLE) }
    }

    @Test
    fun `GitHub cancellation surfaces friendly message`() = runTest {
        coEvery { authRepository.signInWithProvider(OAuthProviderChoice.GITHUB) } returns
            SpaceResult.Error(SpaceError.Cancelled("cancelled"))

        viewModel.onContinueWithGitHub()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals(
            "Sign-in was cancelled. Choose Google or GitHub to continue.",
            viewModel.uiState.value.errorMessage
        )
    }
}
