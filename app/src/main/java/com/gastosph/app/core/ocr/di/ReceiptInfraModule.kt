package com.gastosph.app.core.ocr.di

import com.gastosph.app.core.files.AppPrivateReceiptImageStorage
import com.gastosph.app.core.files.ReceiptImageStorage
import com.gastosph.app.core.ocr.MlKitReceiptTextRecognizer
import com.gastosph.app.core.ocr.ReceiptTextRecognizer
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ReceiptInfraModule {

    @Binds
    @Singleton
    abstract fun bindReceiptImageStorage(impl: AppPrivateReceiptImageStorage): ReceiptImageStorage

    @Binds
    @Singleton
    abstract fun bindReceiptTextRecognizer(impl: MlKitReceiptTextRecognizer): ReceiptTextRecognizer
}
