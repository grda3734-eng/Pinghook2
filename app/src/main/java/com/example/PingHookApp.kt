package com.example

import android.app.Application
import com.example.data.local.PingHookDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.PingHookRepository
import com.example.network.NetworkDiagnostics
import com.example.network.NetworkStateMonitor

class PingHookApp : Application() {
    lateinit var repository: PingHookRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = PingHookDatabase.getInstance(this)
        val settingsDataStore = SettingsDataStore(this)
        val diagnostics = NetworkDiagnostics()
        val networkStateMonitor = NetworkStateMonitor(this)
        repository = PingHookRepository(
            context = this,
            gameDao = database.gameDao(),
            customDnsDao = database.customDnsDao(),
            relayProfileDao = database.relayProfileDao(),
            settingsDataStore = settingsDataStore,
            diagnostics = diagnostics,
            networkStateMonitor = networkStateMonitor
        )
    }
}
