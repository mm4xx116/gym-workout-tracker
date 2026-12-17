package ua.kpi.gymtracker

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.SettingsStore
import ua.kpi.gymtracker.data.local.GymDatabase

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("settings")

class GymApplication : Application() {

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(GymDatabase.create(this), SettingsStore(dataStore))
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            container.exercises.addBuiltIn()
        }
    }
}
