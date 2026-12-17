package ua.kpi.gymtracker.data

import kotlinx.coroutines.flow.Flow
import ua.kpi.gymtracker.data.local.BuiltInExercises
import ua.kpi.gymtracker.data.local.ExerciseDao
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.data.remote.WgerApi
import ua.kpi.gymtracker.data.remote.WgerExercise
import java.util.UUID

data class CatalogPage(val exercises: List<ExerciseEntity>, val nextOffset: Int?)

class ExerciseRepository(private val dao: ExerciseDao, private val wger: WgerApi) {

    val exercises: Flow<List<ExerciseEntity>> = dao.observeAll()

    fun exercise(id: String): Flow<ExerciseEntity?> = dao.observe(id)

    suspend fun addBuiltIn() = dao.insertMissing(BuiltInExercises.all)

    suspend fun saveCustom(id: String?, name: String, group: MuscleGroup, equipment: String, description: String) {
        dao.save(
            ExerciseEntity(
                id = id ?: UUID.randomUUID().toString(),
                name = name.trim(),
                muscleGroup = group,
                equipment = equipment.trim(),
                description = description.trim(),
                custom = true,
                updatedAt = System.currentTimeMillis(),
                dirty = true
            )
        )
    }

    suspend fun delete(id: String) {
        val exercise = dao.find(id) ?: return
        if (exercise.custom) {
            dao.save(exercise.copy(deleted = true, dirty = true, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun loadCatalog(group: MuscleGroup, offset: Int): CatalogPage {
        val page = wger.exercises(group.wgerCategory, PAGE_SIZE, offset)
        val exercises = page.results.mapNotNull { it.toEntity(group) }
        return CatalogPage(exercises, if (page.next != null) offset + PAGE_SIZE else null)
    }

    suspend fun addFromCatalog(exercise: ExerciseEntity) {
        dao.save(exercise.copy(updatedAt = System.currentTimeMillis(), dirty = true, deleted = false))
    }

    private fun WgerExercise.toEntity(group: MuscleGroup): ExerciseEntity? {
        val translation = translations.firstOrNull { it.language == LANGUAGE_UKRAINIAN }
            ?: translations.firstOrNull { it.language == LANGUAGE_ENGLISH }
            ?: return null
        return ExerciseEntity(
            id = "wger_$id",
            name = translation.name.trim().ifEmpty { return null }.take(200),
            muscleGroup = group,
            equipment = equipment.joinToString { it.name }.take(100),
            description = htmlToText(translation.description),
            custom = true
        )
    }

    private companion object {
        const val PAGE_SIZE = 20
        const val LANGUAGE_ENGLISH = 2
        const val LANGUAGE_UKRAINIAN = 15
    }
}

fun htmlToText(html: String): String = html
    .replace(Regex("<br\\s*/?>|</p>|</li>", RegexOption.IGNORE_CASE), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
    .lines().map { it.trim() }.filter { it.isNotEmpty() }
    .joinToString("\n")
