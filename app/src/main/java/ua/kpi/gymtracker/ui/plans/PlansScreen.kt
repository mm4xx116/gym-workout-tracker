package ua.kpi.gymtracker.ui.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import ua.kpi.gymtracker.data.local.PlanWithItems
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.EmptyState
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel

class PlansViewModel(private val training: TrainingRepository) : ViewModel() {

    val plans: StateFlow<List<PlanWithItems>?> =
        training.allPlans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun start(plan: PlanWithItems, onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(training.startWorkout(plan)) }
    }
}

@Composable
fun PlansScreen(onEdit: (String?) -> Unit, onOpenWorkout: (String) -> Unit) {
    val viewModel = appViewModel { PlansViewModel(it.training) }
    val plans by viewModel.plans.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Програми") {
            IconButton(onClick = { onEdit(null) }) { Icon(Icons.Default.Add, contentDescription = "Нова програма") }
        }
        val items = plans ?: return@Column
        if (items.isEmpty()) {
            EmptyState("Програм поки немає", "Натисніть «+», щоб скласти програму з вправ, підходів і повторень.")
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.plan.id }) { plan ->
                PlanCard(plan, onEdit = { onEdit(plan.plan.id) }, onStart = { viewModel.start(plan, onOpenWorkout) })
            }
        }
    }
}

@Composable
private fun PlanCard(plan: PlanWithItems, onEdit: () -> Unit, onStart: () -> Unit) {
    AppCard {
        Text(plan.plan.name, style = MaterialTheme.typography.titleMedium)
        if (plan.plan.note.isNotBlank()) {
            Text(plan.plan.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        plan.sortedItems.forEach { item ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(item.exerciseName, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${item.sets} × ${item.reps}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onStart) { Text("Почати") }
            TextButton(onClick = onEdit) { Text("Редагувати") }
        }
    }
}
