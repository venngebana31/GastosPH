package com.gastosph.app.core.common

import javax.inject.Qualifier

/** Qualifies the [kotlinx.coroutines.CoroutineDispatcher] used for disk / database I/O. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Qualifies the [kotlinx.coroutines.CoroutineDispatcher] used for CPU-bound work (e.g. OCR parsing, reports). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher
