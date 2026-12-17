package ua.kpi.gymtracker.ui.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.R
import ua.kpi.gymtracker.data.SettingsStore
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.ExerciseEntity
import ua.kpi.gymtracker.data.local.SetEntity
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ConfirmDialog
import ua.kpi.gymtracker.ui.EmptyState
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.exercises.ExercisePicker
import ua.kpi.gymtracker.ui.formatNumber
import ua.kpi.gymtracker.ui.formatTimer

fun parseWeight(text: String): Double? = text.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..1000.0 }

fun parseReps(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..1000 }

class WorkoutViewModel(
    private val training: TrainingRepository,
    private val settings: SettingsStore,
    private val id: String
) : ViewModel() {

    val workout: StateFlow<WorkoutWithSets?> =
        training.workout(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val mutableRest = MutableStateFlow<Int?>(null)
    val restSeconds: StateFlow<Int?> = mutableRest.asStateFlow()

    private var timer: Job? = null
    private var restEndsAt = 0L

    fun update(set: SetEntity) {
        viewModelScope.launch { training.updateSet(set) }
    }

    fun complete(set: SetEntity) {
        viewModelScope.launch {
            training.updateSet(set)
            if (set.done) startRest(settings.current().restSeconds)
        }
    }

    fun addSet(exerciseOrder: Int) {
        viewModelScope.launch { training.addSet(id, exerciseOrder) }
    }

    fun deleteSet(set: SetEntity) {
        viewModelScope.launch { training.deleteSet(set.id) }
    }

    fun addExercise(exercise: ExerciseEntity) {
        viewModelScope.launch { training.addExercise(id, exercise) }
    }

    fun removeExercise(exerciseOrder: Int) {
        viewModelScope.launch { training.removeExercise(id, exerciseOrder) }
    }

    fun finish(onFinished: (String) -> Unit) {
        viewModelScope.launch {
            if (training.finishWorkout(id)) {
                skipRest()
                onFinished(id)
            }
        }
    }

    fun cancel(onCancelled: () -> Unit) {
        viewModelScope.launch {
            training.cancelWorkout(id)
            onCancelled()
        }
    }

    fun extendRest(seconds: Int) {
        restEndsAt += seconds * 1000L
        mutableRest.value = remaining()
    }

    fun skipRest() {
        timer?.cancel()
        mutableRest.value = null
    }

    fun startRest(seconds: Int) {
        timer?.cancel()
        restEndsAt = System.currentTimeMillis() + seconds * 1000L
        mutableRest.value = seconds
        timer = viewModelScope.launch {
            while (remaining() > 0) {
                mutableRest.value = remaining()
                delay(250)
            }
            mutableRest.value = 0
            delay(3_000)
            mutableRest.value = null
        }
    }

    private fun remaining(): Int = ((restEndsAt - System.currentTimeMillis() + 999) / 1000).toInt().coerceAtLeast(0)
}

@Composable
fun WorkoutScreen(workoutId: String, onBack: () -> Unit, onFinished: (String) -> Unit) {
    val viewModel = appViewModel { WorkoutViewModel(it.training, it.settings, workoutId) }
    val workout by viewModel.workout.collectAsStateWithLifecycle()
    val rest by viewModel.restSeconds.collectAsStateWithLifecycle()
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    var confirmCancel by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val current = workout ?: return

    LaunchedEffect(rest) {
        if (rest == 0) vibrate(context)
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        ScreenTopBar(current.workout.name, onBack) {
            IconButton(onClick = { confirmCancel = true }) {
                Icon(Icons.Default.Delete, contentDescription = "Скасувати тренування")
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (current.sets.isEmpty()) {
                item { EmptyState("Вправ ще немає", "Додайте першу вправу, щоб записувати підходи.") }
            }
            val groups = current.sortedSets.groupBy { it.exerciseOrder }.toList()
            items(groups, key = { it.first }) { (order, sets) ->
                ExerciseBlock(
                    sets = sets,
                    onUpdate = viewModel::update,
                    onComplete = viewModel::complete,
                    onDeleteSet = viewModel::deleteSet,
                    onAddSet = { viewModel.addSet(order) },
                    onRemove = { viewModel.removeExercise(order) }
                )
            }
            item {
                OutlinedButton(onClick = { pickerOpen = true }, modifier = Modifier.fillMaxWidth()) { Text("Додати вправу") }
            }
        }
        rest?.let { RestBar(it, onExtend = { viewModel.extendRest(30) }, onSkip = viewModel::skipRest) }
        Button(
            onClick = { viewModel.finish(onFinished) },
            enabled = current.doneSets.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) { Text("Завершити: ${current.doneSets.size} з ${current.sets.size} підходів") }
    }

    if (pickerOpen) {
        ExercisePicker(onPick = {
            viewModel.addExercise(it)
            pickerOpen = false
        }, onDismiss = { pickerOpen = false })
    }
    if (confirmCancel) {
        ConfirmDialog(
            title = "Скасувати тренування?",
            text = "Записані підходи цього тренування буде видалено.",
            confirm = "Видалити",
            onConfirm = { viewModel.cancel(onBack) },
            onDismiss = { confirmCancel = false }
        )
    }
}

@Composable
private fun ExerciseBlock(
    sets: List<SetEntity>,
    onUpdate: (SetEntity) -> Unit,
    onComplete: (SetEntity) -> Unit,
    onDeleteSet: (SetEntity) -> Unit,
    onAddSet: () -> Unit,
    onRemove: () -> Unit
) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(sets.first().exerciseName, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onRemove) { Icon(Icons.Default.Close, contentDescription = "Прибрати вправу") }
        }
        sets.forEachIndexed { index, set ->
            androidx.compose.runtime.key(set.id) {
                SetRow(index + 1, set, onUpdate, onComplete, onDelete = { onDeleteSet(set) })
            }
        }
        TextButton(onClick = onAddSet) { Text("Додати підхід") }
    }
}

@Composable
private fun SetRow(
    number: Int,
    set: SetEntity,
    onUpdate: (SetEntity) -> Unit,
    onComplete: (SetEntity) -> Unit,
    onDelete: () -> Unit
) {
    var weightText by rememberSaveable(set.id) { mutableStateOf(formatNumber(set.weight)) }
    var repsText by rememberSaveable(set.id) { mutableStateOf(set.reps.toString()) }
    val weight = parseWeight(weightText)
    val reps = parseReps(repsText)

    fun save() {
        val newWeight = parseWeight(weightText)
        val newReps = parseReps(repsText)
        if (newWeight != null && newReps != null) onUpdate(set.copy(weight = newWeight, reps = newReps))
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            number.toString(),
            modifier = Modifier.width(20.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = weightText,
            onValueChange = {
                weightText = it.take(7)
                save()
            },
            label = { Text("Вага, кг") },
            isError = weight == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = repsText,
            onValueChange = {
                repsText = it.take(4)
                save()
            },
            label = { Text("Повторень") },
            isError = reps == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f)
        )
        FilledIconToggleButton(
            checked = set.done,
            onCheckedChange = { done ->
                if (weight != null && reps != null) onComplete(set.copy(weight = weight, reps = reps, done = done))
            },
            enabled = weight != null && reps != null,
            colors = IconButtonDefaults.filledIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.primary,
                checkedContentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) { Icon(Icons.Default.Check, contentDescription = "Підхід $number виконано") }
        IconButton(onClick = onDelete, modifier = Modifier.width(32.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Видалити підхід $number",
                tint = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun RestBar(seconds: Int, onExtend: () -> Unit, onSkip: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(painterResource(R.drawable.ic_timer), contentDescription = null)
            Text(
                if (seconds > 0) "Відпочинок ${formatTimer(seconds)}" else "Час наступного підходу",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium
            )
            if (seconds > 0) {
                TextButton(onClick = onExtend) { Text("+30 с") }
                TextButton(onClick = onSkip) { Text("Досить") }
            }
        }
    }
}

private fun vibrate(context: Context) {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return
    vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
}
