package ua.kpi.gymtracker.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.ExerciseRepository
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel

data class CatalogState(
    val group: MuscleGroup = MuscleGroup.CHEST,
    val exercises: List<ExerciseEntity> = emptyList(),
    val nextOffset: Int? = 0,
    val loading: Boolean = false,
    val error: Boolean = false
)

class CatalogViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = mutableState.asStateFlow()

    val savedIds: StateFlow<Set<String>> = repository.exercises
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    private var job: Job? = null

    init {
        loadMore()
    }

    fun selectGroup(group: MuscleGroup) {
        job?.cancel()
        mutableState.value = CatalogState(group)
        loadMore()
    }

    fun loadMore() {
        val current = state.value
        val offset = current.nextOffset ?: return
        mutableState.update { it.copy(loading = true, error = false) }
        job = viewModelScope.launch {
            try {
                val page = repository.loadCatalog(current.group, offset)
                mutableState.update {
                    it.copy(
                        exercises = (it.exercises + page.exercises).distinctBy { exercise -> exercise.id },
                        nextOffset = page.nextOffset,
                        loading = false
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(loading = false, error = true) }
            }
        }
    }

    fun add(exercise: ExerciseEntity) {
        viewModelScope.launch { repository.addFromCatalog(exercise) }
    }
}

@Composable
fun CatalogScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { CatalogViewModel(it.exercises) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedIds.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenTopBar("Каталог wger", onBack)
        MuscleGroupChips(state.group, { group -> group?.let(viewModel::selectGroup) }, allowAll = false)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.exercises, key = { it.id }) { exercise ->
                CatalogCard(exercise, saved = exercise.id in savedIds) { viewModel.add(exercise) }
            }
            item {
                Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                    when {
                        state.loading -> CircularProgressIndicator()
                        state.error -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Не вдалося завантажити каталог. Перевірте з'єднання з інтернетом.")
                            OutlinedButton(onClick = viewModel::loadMore) { Text("Спробувати ще раз") }
                        }
                        state.nextOffset != null -> OutlinedButton(onClick = viewModel::loadMore) { Text("Показати ще") }
                    }
                }
            }
            item {
                Text(
                    "Дані: wger.de, ліцензія CC BY-SA",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CatalogCard(exercise: ExerciseEntity, saved: Boolean, onAdd: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                if (exercise.equipment.isNotBlank()) {
                    Text(
                        exercise.equipment,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FilledTonalButton(onClick = onAdd, enabled = !saved) { Text(if (saved) "Додано" else "Додати") }
        }
        if (exercise.description.isNotBlank()) {
            Text(
                exercise.description,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
