package com.gastosph.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Application entry point. Hosts the Hilt dependency graph.
 *
 * No network, analytics, crash-reporting, or cloud SDK is initialized here:
 * the application is fully offline (see specification "Critical scope baseline").
 */
@HiltAndroidApp
class GastosPhApp : Application()
