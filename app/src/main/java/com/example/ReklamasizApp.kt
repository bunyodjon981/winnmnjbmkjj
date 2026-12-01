package com.example

import android.app.Application
import com.example.data.db.AppDatabase
import com.example.data.prefs.SettingsRepository
import com.example.domain.AdBlockEngine

class ReklamasizApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val adBlockEngine: AdBlockEngine by lazy { AdBlockEngine() }
}
