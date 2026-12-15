package com.gastosph.app.core.security.di

import com.gastosph.app.core.security.AndroidKeystoreCipher
import com.gastosph.app.core.security.KeystoreCipher
import com.gastosph.app.core.security.PrivateFileWrappedKeyStore
import com.gastosph.app.core.security.WrappedKeyStore
import com.gastosph.app.core.time.ClockProvider
import com.gastosph.app.core.time.SystemClockProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityAndTimeModule {

    @Binds
    @Singleton
    abstract fun bindKeystoreCipher(impl: AndroidKeystoreCipher): KeystoreCipher

    @Binds
    @Singleton
    abstract fun bindWrappedKeyStore(impl: PrivateFileWrappedKeyStore): WrappedKeyStore

    @Binds
    @Singleton
    abstract fun bindClockProvider(impl: SystemClockProvider): ClockProvider
}
