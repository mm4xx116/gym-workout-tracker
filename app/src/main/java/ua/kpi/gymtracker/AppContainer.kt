package ua.kpi.gymtracker

import ua.kpi.gymtracker.data.AccountRepository
import ua.kpi.gymtracker.data.ExerciseRepository
import ua.kpi.gymtracker.data.SettingsStore
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.GymDatabase
import ua.kpi.gymtracker.data.remote.ApiFactory

class AppContainer(
    database: GymDatabase,
    val settings: SettingsStore,
    apiFactory: ApiFactory = ApiFactory(),
    wgerUrl: String = "https://wger.de"
) {
    val exercises = ExerciseRepository(database.exerciseDao(), apiFactory.wgerApi(wgerUrl))
    val training = TrainingRepository(database.planDao(), database.workoutDao())
    val account = AccountRepository(database, settings, apiFactory)
}
