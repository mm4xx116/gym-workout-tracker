package ua.kpi.gymtracker.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.WeekSummary
import ua.kpi.gymtracker.data.local.PlanWithItems
import ua.kpi.gymtracker.data.local.WorkoutWithSets
import ua.kpi.gymtracker.data.summarizeWeek
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.formatDateTime
import ua.kpi.gymtracker.ui.formatNumber
import ua.kpi.gymtracker.ui.history.WorkoutCard
import ua.kpi.gymtracker.ui.plural
import ua.kpi.gymtracker.ui.pluralWord

data class HomeState(
    val active: WorkoutWithSets? = null,
    val plans: List<PlanWithItems> = emptyList(),
    val week: WeekSummary = WeekSummary(0, 0, 0.0),
    val recent: List<WorkoutWithSets> = emptyList(),
    val loaded: Boolean = false
)

class HomeViewModel(private val training: TrainingRepository) : ViewModel() {

    val state: StateFlow<HomeState> = combine(
        training.activeWorkout, training.allPlans, training.history
    ) { active, plans, history ->
        HomeState(active, plans, summarizeWeek(history), history.take(3), loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun start(plan: PlanWithItems?, onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(training.startWorkout(plan)) }
    }
}

@Composable
fun HomeScreen(
    onOpenWorkout: (String) -> Unit,
    onOpenDetails: (String) -> Unit,
    onOpenProfile: () -> Unit,
    onCreatePlan: () -> Unit
) {
    val viewModel = appViewModel { HomeViewModel(it.training) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Gym Tracker") {
            IconButton(onClick = onOpenProfile) {
                Icon(Icons.Default.Person, contentDescription = "Профіль")
            }
        }
        if (!state.loaded) return@Column
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { WeekCard(state.week) }
            val active = state.active
            if (active != null) {
                item { ActiveWorkoutCard(active) { onOpenWorkout(active.workout.id) } }
            } else {
                item { SectionTitle("Почати тренування") }
                items(state.plans, key = { it.plan.id }) { plan ->
                    StartPlanCard(plan) { viewModel.start(plan, onOpenWorkout) }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { viewModel.start(null, onOpenWorkout) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Без програми") }
                        if (state.plans.isEmpty()) {
                            Button(onClick = onCreatePlan, modifier = Modifier.weight(1f)) { Text("Нова програма") }
                        }
                    }
                }
            }
            if (state.recent.isNotEmpty()) {
                item { SectionTitle("Останні тренування") }
                items(state.recent, key = { it.workout.id }) { workout ->
                    WorkoutCard(workout) { onOpenDetails(workout.workout.id) }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun WeekCard(week: WeekSummary) {
    AppCard {
        Text("Цього тижня", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Metric(week.workouts.toString(), pluralWord(week.workouts, "тренування", "тренування", "тренувань"))
            Metric(week.sets.toString(), pluralWord(week.sets, "підхід", "підходи", "підходів"))
            Metric(formatNumber(week.volume), "кг піднято")
        }
    }
}

@Composable
private fun Metric(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ActiveWorkoutCard(active: WorkoutWithSets, onContinue: () -> Unit) {
    AppCard {
        Text("Незавершене тренування", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(active.workout.name, style = MaterialTheme.typography.titleMedium)
        Text(
            "Почато ${formatDateTime(active.workout.startedAt)}, виконано ${active.doneSets.size} з ${active.sets.size} підходів",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Продовжити") }
    }
}

@Composable
private fun StartPlanCard(plan: PlanWithItems, onStart: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(plan.plan.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    plural(plan.items.size, "вправа", "вправи", "вправ") + ": " +
                        plan.sortedItems.joinToString { it.exerciseName },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(onClick = onStart) { Text("Почати") }
        }
    }
}
