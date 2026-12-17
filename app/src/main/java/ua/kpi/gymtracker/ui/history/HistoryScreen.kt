package ua.kpi.gymtracker.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ConfirmDialog
import ua.kpi.gymtracker.ui.EmptyState
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.formatDate
import ua.kpi.gymtracker.ui.formatDateTime
import ua.kpi.gymtracker.ui.formatDuration
import ua.kpi.gymtracker.ui.formatNumber
import ua.kpi.gymtracker.ui.plural

class HistoryViewModel(training: TrainingRepository) : ViewModel() {
    val workouts: StateFlow<List<WorkoutWithSets>?> =
        training.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

class WorkoutDetailsViewModel(private val training: TrainingRepository, private val id: String) : ViewModel() {

    val workout: StateFlow<WorkoutWithSets?> =
        training.workout(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            training.deleteWorkout(id)
            onDeleted()
        }
    }
}

@Composable
fun HistoryScreen(onOpen: (String) -> Unit) {
    val viewModel = appViewModel { HistoryViewModel(it.training) }
    val workouts by viewModel.workouts.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Історія")
        val items = workouts ?: return@Column
        if (items.isEmpty()) {
            EmptyState("Історія порожня", "Тут з'являться завершені тренування.")
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.workout.id }) { workout -> WorkoutCard(workout) { onOpen(workout.workout.id) } }
        }
    }
}

@Composable
fun WorkoutCard(workout: WorkoutWithSets, onClick: () -> Unit) {
    AppCard(onClick = onClick) {
        Text(workout.workout.name, style = MaterialTheme.typography.titleMedium)
        Text(
            formatDate(workout.workout.startedAt),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(workoutSummary(workout), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun workoutSummary(workout: WorkoutWithSets): String {
    val duration = formatDuration((workout.workout.finishedAt ?: workout.workout.startedAt) - workout.workout.startedAt)
    val sets = plural(workout.doneSets.size, "підхід", "підходи", "підходів")
    return "$duration, $sets, ${formatNumber(workout.volume)} кг"
}

@Composable
fun WorkoutDetailsScreen(workoutId: String, onBack: () -> Unit) {
    val viewModel = appViewModel { WorkoutDetailsViewModel(it.training, workoutId) }
    val workout by viewModel.workout.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val current = workout ?: return

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenTopBar(current.workout.name, onBack) {
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, contentDescription = "Видалити тренування") }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text(formatDateTime(current.workout.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(workoutSummary(current), style = MaterialTheme.typography.titleMedium)
                }
            }
            items(current.doneSets.groupBy { it.exerciseOrder }.toList(), key = { it.first }) { (_, sets) ->
                AppCard {
                    Text(sets.first().exerciseName, style = MaterialTheme.typography.titleMedium)
                    sets.forEachIndexed { index, set ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Підхід ${index + 1}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${formatNumber(set.weight)} кг × ${set.reps}")
                        }
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Видалити тренування?",
            text = "Його підходи також зникнуть зі статистики та рекордів.",
            confirm = "Видалити",
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}
