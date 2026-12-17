package ua.kpi.gymtracker.ui.exercises

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.ExerciseRepository
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.MuscleGroup
import ua.kpi.gymtracker.ui.EmptyState
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel

data class ExercisesState(
    val query: String = "",
    val group: MuscleGroup? = null,
    val exercises: List<ExerciseEntity> = emptyList()
)

fun filterExercises(exercises: List<ExerciseEntity>, query: String, group: MuscleGroup?): List<ExerciseEntity> =
    exercises.filter {
        (group == null || it.muscleGroup == group) && it.name.contains(query.trim(), ignoreCase = true)
    }

class ExercisesViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val query = MutableStateFlow("")
    private val group = MutableStateFlow<MuscleGroup?>(null)

    val state: StateFlow<ExercisesState> = combine(repository.exercises, query, group) { all, query, group ->
        ExercisesState(query, group, filterExercises(all, query, group))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExercisesState())

    fun setQuery(value: String) {
        query.value = value
    }

    fun setGroup(value: MuscleGroup?) {
        group.value = value
    }

    fun add(name: String, group: MuscleGroup, equipment: String, description: String) {
        viewModelScope.launch { repository.saveCustom(null, name, group, equipment, description) }
    }
}

@Composable
fun ExercisesScreen(onOpen: (String) -> Unit, onOpenCatalog: () -> Unit) {
    val viewModel = appViewModel { ExercisesViewModel(it.exercises) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var dialogOpen by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Вправи") {
            IconButton(onClick = { dialogOpen = true }) { Icon(Icons.Default.Add, contentDescription = "Додати власну вправу") }
        }
        ExerciseFilters(state, viewModel::setQuery, viewModel::setGroup)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                FilledTonalButton(
                    onClick = onOpenCatalog,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                ) { Text("Знайти в онлайн-каталозі wger") }
            }
            items(state.exercises, key = { it.id }) { exercise -> ExerciseRow(exercise) { onOpen(exercise.id) } }
            if (state.exercises.isEmpty()) {
                item { EmptyState("Нічого не знайдено", "Змініть запит або додайте власну вправу.") }
            }
        }
    }
    if (dialogOpen) {
        ExerciseDialog(
            exercise = null,
            onSave = { name, group, equipment, description ->
                viewModel.add(name, group, equipment, description)
                dialogOpen = false
            },
            onDismiss = { dialogOpen = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePicker(onPick: (ExerciseEntity) -> Unit, onDismiss: () -> Unit) {
    val viewModel = appViewModel { ExercisesViewModel(it.exercises) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxHeight(0.85f)) {
            Text(
                "Оберіть вправу",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            ExerciseFilters(state, viewModel::setQuery, viewModel::setGroup)
            LazyColumn {
                items(state.exercises, key = { it.id }) { exercise -> ExerciseRow(exercise) { onPick(exercise) } }
            }
        }
    }
}

@Composable
private fun ExerciseFilters(state: ExercisesState, onQuery: (String) -> Unit, onGroup: (MuscleGroup?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(state.query) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            onQuery(it)
        },
        placeholder = { Text("Пошук вправи") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )
    MuscleGroupChips(state.group, onGroup, allowAll = true)
}

@Composable
fun MuscleGroupChips(selected: MuscleGroup?, onSelect: (MuscleGroup?) -> Unit, allowAll: Boolean) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (allowAll) {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Усі") })
        }
        MuscleGroup.entries.forEach { group ->
            FilterChip(selected = selected == group, onClick = { onSelect(group) }, label = { Text(group.title) })
        }
    }
}

@Composable
private fun ExerciseRow(exercise: ExerciseEntity, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                listOf(exercise.muscleGroup.title, exercise.equipment).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun ExerciseDialog(
    exercise: ExerciseEntity?,
    onSave: (String, MuscleGroup, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(exercise?.name.orEmpty()) }
    var group by rememberSaveable { mutableStateOf(exercise?.muscleGroup ?: MuscleGroup.CHEST) }
    var equipment by rememberSaveable { mutableStateOf(exercise?.equipment.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(exercise?.description.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (exercise == null) "Нова вправа" else "Редагування вправи", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(100) }, label = { Text("Назва") }, singleLine = true)
                MuscleGroupChips(group, { group = it ?: group }, allowAll = false)
                OutlinedTextField(equipment, { equipment = it.take(100) }, label = { Text("Обладнання") }, singleLine = true)
                OutlinedTextField(description, { description = it.take(1000) }, label = { Text("Техніка виконання") }, minLines = 2)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, group, equipment, description) }, enabled = name.isNotBlank()) { Text("Зберегти") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } }
    )
}
