package ua.kpi.gymtracker.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import ua.kpi.gymtracker.data.ExerciseRepository
import ua.kpi.gymtracker.data.Progress
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ConfirmDialog
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.progress.RecordsCard

class ExerciseViewModel(
    private val repository: ExerciseRepository,
    training: TrainingRepository,
    private val id: String
) : ViewModel() {

    val exercise: StateFlow<ExerciseEntity?> =
        repository.exercise(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val progress: StateFlow<Progress> =
        training.progress(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Progress())

    fun save(name: String, group: MuscleGroup, equipment: String, description: String) {
        viewModelScope.launch { repository.saveCustom(id, name, group, equipment, description) }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(id)
            onDeleted()
        }
    }
}

@Composable
fun ExerciseScreen(exerciseId: String, onBack: () -> Unit) {
    val viewModel = appViewModel { ExerciseViewModel(it.exercises, it.training, exerciseId) }
    val exercise by viewModel.exercise.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val current = exercise ?: return

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenTopBar("Вправа", onBack) {
            if (current.custom) {
                IconButton(onClick = { editing = true }) { Icon(Icons.Default.Edit, contentDescription = "Редагувати") }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Default.Delete, contentDescription = "Видалити") }
            }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(current.name, style = MaterialTheme.typography.headlineMedium)
            Text(
                listOf(current.muscleGroup.title, current.equipment).filter { it.isNotBlank() }.joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (current.description.isNotBlank()) {
                AppCard {
                    Text("Техніка виконання", style = MaterialTheme.typography.titleMedium)
                    Text(current.description, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (progress.points.isNotEmpty()) RecordsCard(progress)
        }
    }
    if (editing) {
        ExerciseDialog(
            exercise = current,
            onSave = { name, group, equipment, description ->
                viewModel.save(name, group, equipment, description)
                editing = false
            },
            onDismiss = { editing = false }
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Видалити вправу?",
            text = "Вона зникне зі списку, але записані підходи залишаться в історії.",
            confirm = "Видалити",
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}
