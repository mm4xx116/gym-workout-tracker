package ua.kpi.gymtracker.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import ua.kpi.gymtracker.data.Progress
import ua.kpi.gymtracker.data.ProgressPoint
import ua.kpi.gymtracker.data.TrainingRepository
import ua.kpi.gymtracker.data.local.PerformedExercise
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.EmptyState
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.formatNumber
import ua.kpi.gymtracker.ui.formatShortDate

enum class ProgressMetric(val title: String, val value: (ProgressPoint) -> Double) {
    ONE_REP_MAX("Розрахунковий 1ПМ", { it.oneRepMax }),
    WEIGHT("Максимальна вага", { it.maxWeight }),
    VOLUME("Обсяг", { it.volume })
}

data class ProgressState(
    val exercises: List<PerformedExercise> = emptyList(),
    val selected: PerformedExercise? = null,
    val progress: Progress = Progress(),
    val metric: ProgressMetric = ProgressMetric.ONE_REP_MAX,
    val loaded: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(training: TrainingRepository) : ViewModel() {

    private val selectedId = MutableStateFlow<String?>(null)
    private val metric = MutableStateFlow(ProgressMetric.ONE_REP_MAX)

    private val data = combine(training.performedExercises, selectedId) { exercises, id ->
        exercises to (exercises.firstOrNull { it.exerciseId == id } ?: exercises.firstOrNull())
    }.flatMapLatest { (exercises, selected) ->
        val progress = if (selected == null) flowOf(Progress()) else training.progress(selected.exerciseId)
        progress.map { ProgressState(exercises, selected, it, loaded = true) }
    }

    val state: StateFlow<ProgressState> = combine(data, metric) { state, metric -> state.copy(metric = metric) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState())

    fun selectExercise(id: String) {
        selectedId.value = id
    }

    fun selectMetric(value: ProgressMetric) {
        metric.value = value
    }
}

@Composable
fun ProgressScreen() {
    val viewModel = appViewModel { ProgressViewModel(it.training) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        ScreenTopBar("Прогрес")
        if (!state.loaded) return@Column
        val selected = state.selected
        if (selected == null) {
            EmptyState("Даних поки немає", "Завершіть перше тренування, і тут з'являться графіки та рекорди.")
            return@Column
        }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ChipRow {
                state.exercises.forEach { exercise ->
                    FilterChip(
                        selected = exercise == selected,
                        onClick = { viewModel.selectExercise(exercise.exerciseId) },
                        label = { Text(exercise.exerciseName) }
                    )
                }
            }
            ChipRow {
                ProgressMetric.entries.forEach { metric ->
                    FilterChip(
                        selected = metric == state.metric,
                        onClick = { viewModel.selectMetric(metric) },
                        label = { Text(metric.title) }
                    )
                }
            }
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppCard {
                    Text(selected.exerciseName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${state.metric.title}, кг",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ProgressChart(state.progress.points, state.metric)
                }
                RecordsCard(state.progress)
            }
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) { content() }
}

@Composable
fun RecordsCard(progress: Progress) {
    AppCard {
        Text("Особисті рекорди", style = MaterialTheme.typography.titleMedium)
        RecordRow("Найбільша вага", "${formatNumber(progress.bestWeight)} кг × ${progress.bestWeightReps}")
        RecordRow("Розрахунковий 1ПМ", "${formatNumber(progress.bestOneRepMax)} кг")
        RecordRow("Обсяг за тренування", "${formatNumber(progress.bestVolume)} кг")
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

@Composable
private fun ProgressChart(points: List<ProgressPoint>, metric: ProgressMetric) {
    val values = points.map(metric.value)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelStyle = TextStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    val measurer = rememberTextMeasurer()
    val description = "${metric.title}: від ${formatNumber(values.first())} до ${formatNumber(values.last())} кг"

    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = description }) {
        val minValue = values.min()
        val maxValue = values.max()
        val margin = ((maxValue - minValue) * 0.15).coerceAtLeast(1.0)
        val low = (minValue - margin).coerceAtLeast(0.0)
        val high = maxValue + margin

        val labels = List(4) { index -> low + (high - low) * index / 3 }
        val layouts = labels.map { measurer.measure(formatNumber(kotlin.math.round(it * 10) / 10), labelStyle) }
        val left = layouts.maxOf { it.size.width } + 8.dp.toPx()
        val top = 8.dp.toPx()
        val bottom = size.height - 24.dp.toPx()
        val right = size.width - 8.dp.toPx()

        fun y(value: Double) = (bottom - (value - low) / (high - low) * (bottom - top)).toFloat()
        fun x(index: Int) = if (values.size == 1) (left + right) / 2 else left + (right - left) * index / (values.size - 1)

        labels.forEachIndexed { index, value ->
            drawLine(gridColor, Offset(left, y(value)), Offset(right, y(value)), strokeWidth = 1.dp.toPx())
            drawText(layouts[index], topLeft = Offset(0f, y(value) - layouts[index].size.height / 2f))
        }

        val path = Path()
        values.forEachIndexed { index, value ->
            if (index == 0) path.moveTo(x(index), y(value)) else path.lineTo(x(index), y(value))
        }
        drawPath(path, lineColor, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        values.forEachIndexed { index, value -> drawCircle(lineColor, 4.dp.toPx(), Offset(x(index), y(value))) }

        val firstDate = measurer.measure(formatShortDate(points.first().date), labelStyle)
        drawText(firstDate, topLeft = Offset(left, bottom + 6.dp.toPx()))
        if (points.size > 1) {
            val lastDate = measurer.measure(formatShortDate(points.last().date), labelStyle)
            drawText(lastDate, topLeft = Offset(right - lastDate.size.width, bottom + 6.dp.toPx()))
        }
    }
}
