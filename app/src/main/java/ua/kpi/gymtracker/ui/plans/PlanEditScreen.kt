package ua.kpi.gymtracker.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.PlanItemEntity
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ConfirmDialog
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.exercises.ExercisePicker

data class PlanEditState(
    val name: String = "",
    val note: String = "",
    val items: List<PlanItemEntity> = emptyList()
) {
    val canSave: Boolean get() = name.isNotBlank() && items.isNotEmpty()
}

class PlanEditViewModel(private val training: TrainingRepository, private val planId: String?) : ViewModel() {

    private val mutableState = MutableStateFlow(PlanEditState())
    val state: StateFlow<PlanEditState> = mutableState.asStateFlow()

    init {
        if (planId != null) {
            viewModelScope.launch {
                training.plan(planId)?.let { plan ->
                    mutableState.value = PlanEditState(plan.plan.name, plan.plan.note, plan.sortedItems)
                }
            }
        }
    }

    fun setName(value: String) = mutableState.update { it.copy(name = value.take(100)) }

    fun setNote(value: String) = mutableState.update { it.copy(note = value.take(300)) }

    fun add(exercise: ExerciseEntity) = mutableState.update {
        it.copy(items = it.items + PlanItemEntity(planId.orEmpty(), it.items.size, exercise.id, exercise.name, 3, 10))
    }

    fun change(index: Int, sets: Int, reps: Int) = mutableState.update { state ->
        state.copy(items = state.items.mapIndexed { i, item ->
            if (i == index) item.copy(sets = sets.coerceIn(1, 20), reps = reps.coerceIn(1, 100)) else item
        })
    }

    fun move(from: Int, to: Int) = mutableState.update { state ->
        if (to !in state.items.indices) return@update state
        state.copy(items = state.items.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun remove(index: Int) = mutableState.update { state ->
        state.copy(items = state.items.filterIndexed { i, _ -> i != index })
    }

    fun save(onSaved: () -> Unit) {
        val current = state.value
        if (!current.canSave) return
        viewModelScope.launch {
            training.savePlan(planId, current.name, current.note, current.items)
            onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            planId?.let { training.deletePlan(it) }
            onDeleted()
        }
    }
}

@Composable
fun PlanEditScreen(planId: String?, onBack: () -> Unit) {
    val viewModel = appViewModel { PlanEditViewModel(it.training, planId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        ScreenTopBar(if (planId == null) "Нова програма" else "Редагування", onBack) {
            if (planId != null) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.Delete, contentDescription = "Видалити програму")
                }
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    label = { Text("Назва") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::setNote,
                    label = { Text("Нотатка (необов'язково)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            itemsIndexed(state.items) { index, item ->
                PlanItemCard(
                    item = item,
                    isFirst = index == 0,
                    isLast = index == state.items.lastIndex,
                    onChange = { sets, reps -> viewModel.change(index, sets, reps) },
                    onMove = { step -> viewModel.move(index, index + step) },
                    onRemove = { viewModel.remove(index) }
                )
            }
            item {
                OutlinedButton(onClick = { pickerOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Додати вправу") }
            }
        }
        Button(
            onClick = { viewModel.save(onBack) },
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("Зберегти програму") }
    }

    if (pickerOpen) {
        ExercisePicker(onPick = {
            viewModel.add(it)
            pickerOpen = false
        }, onDismiss = { pickerOpen = false })
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Видалити програму?",
            text = "Уже виконані тренування залишаться в історії.",
            confirm = "Видалити",
            onConfirm = { viewModel.delete(onBack) },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun PlanItemCard(
    item: PlanItemEntity,
    isFirst: Boolean,
    isLast: Boolean,
    onChange: (Int, Int) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit
) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.exerciseName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = { onMove(-1) }, enabled = !isFirst) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Вище")
            }
            IconButton(onClick = { onMove(1) }, enabled = !isLast) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Нижче")
            }
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "Прибрати вправу") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Stepper("Підходи", item.sets) { onChange(it, item.reps) }
            Stepper("Повторення", item.reps) { onChange(item.sets, it) }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, onChange: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange(value - 1) }) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text(
                value.toString(),
                modifier = Modifier.width(32.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = { onChange(value + 1) }) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
    }
}
