package com.example

import android.app.Application
import com.example.data.local.ElectroPosDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.PosRepository
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.SyncManager
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore

class ElectroPosApp : Application() {
    val database: ElectroPosDatabase by lazy { ElectroPosDatabase.getInstance(this) }
    val repository: PosRepository by lazy { PosRepository(database) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val connectivityObserver: ConnectivityObserver by lazy { ConnectivityObserver(this) }

    val isFirebaseConfigured: Boolean by lazy {
        runCatching {
            val apps = FirebaseApp.getApps(this)
            apps.isNotEmpty() && apps.first().options.projectId != "offline-unconfigured"
        }.getOrDefault(false)
    }

    val firestore: FirebaseFirestore? by lazy {
        if (isFirebaseConfigured) {
            runCatching {
                FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            }.getOrNull()
        } else {
            null
        }
    }

    val syncManager: SyncManager by lazy { SyncManager(database, firestore) }
}
