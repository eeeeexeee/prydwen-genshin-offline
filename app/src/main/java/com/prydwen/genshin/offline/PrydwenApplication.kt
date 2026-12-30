package com.prydwen.genshin.offline

import android.app.Application
import com.prydwen.genshin.offline.data.local.AppPreferences
import com.prydwen.genshin.offline.data.local.PrydwenDatabase
import com.prydwen.genshin.offline.data.remote.PrydwenNetworkClient
import com.prydwen.genshin.offline.data.repository.PrydwenRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PrydwenApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: PrydwenDatabase by lazy { PrydwenDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val networkClient: PrydwenNetworkClient by lazy { PrydwenNetworkClient() }
    val repository: PrydwenRepository by lazy {
        PrydwenRepository(
            context = this,
            dao = database.dao(),
            networkClient = networkClient
        )
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            repository.ensureSeeded()
        }
    }
}
