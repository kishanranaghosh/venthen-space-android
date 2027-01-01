package dev.venthen.space.di

import dev.venthen.space.data.auth.ClerkAuthRepositoryImpl
import dev.venthen.space.data.auth.ClerkTokenProvider
import dev.venthen.space.data.auth.SessionTokenProvider
import dev.venthen.space.data.repository.ApiKeyRepositoryImpl
import dev.venthen.space.data.repository.FileRepositoryImpl
import dev.venthen.space.domain.repository.ApiKeyRepository
import dev.venthen.space.domain.repository.AuthRepository
import dev.venthen.space.domain.repository.FileRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSessionTokenProvider(impl: ClerkTokenProvider): SessionTokenProvider

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: ClerkAuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindFileRepository(impl: FileRepositoryImpl): FileRepository

    @Binds
    @Singleton
    abstract fun bindApiKeyRepository(impl: ApiKeyRepositoryImpl): ApiKeyRepository
}
