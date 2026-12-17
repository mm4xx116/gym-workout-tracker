package ua.kpi.gymtracker.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ua.kpi.gymtracker.R
import ua.kpi.gymtracker.ui.exercises.CatalogScreen
import ua.kpi.gymtracker.ui.exercises.ExerciseScreen
import ua.kpi.gymtracker.ui.exercises.ExercisesScreen
import ua.kpi.gymtracker.ui.history.HistoryScreen
import ua.kpi.gymtracker.ui.history.WorkoutDetailsScreen
import ua.kpi.gymtracker.ui.home.HomeScreen
import ua.kpi.gymtracker.ui.plans.PlanEditScreen
import ua.kpi.gymtracker.ui.plans.PlansScreen
import ua.kpi.gymtracker.ui.profile.ProfileScreen
import ua.kpi.gymtracker.ui.progress.ProgressScreen
import ua.kpi.gymtracker.ui.workout.WorkoutScreen

object Routes {
    const val HOME = "home"
    const val PLANS = "plans"
    const val EXERCISES = "exercises"
    const val HISTORY = "history"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val CATALOG = "catalog"
    const val PLAN = "plan?id={id}"
    const val EXERCISE = "exercise/{id}"
    const val WORKOUT = "workout/{id}"
    const val DETAILS = "details/{id}"

    fun plan(id: String?) = if (id == null) "plan" else "plan?id=$id"
    fun exercise(id: String) = "exercise/$id"
    fun workout(id: String) = "workout/$id"
    fun details(id: String) = "details/$id"
}

private enum class Tab(val route: String, val title: String, @param:DrawableRes val icon: Int) {
    HOME(Routes.HOME, "Головна", R.drawable.ic_dumbbell),
    PLANS(Routes.PLANS, "Програми", R.drawable.ic_plans),
    EXERCISES(Routes.EXERCISES, "Вправи", R.drawable.ic_catalog),
    HISTORY(Routes.HISTORY, "Історія", R.drawable.ic_history),
    PROGRESS(Routes.PROGRESS, "Прогрес", R.drawable.ic_chart)
}

@Composable
fun GymApp(navController: NavHostController = rememberNavController()) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (Tab.entries.any { it.route == route }) BottomBar(route, navController)
        }
    ) { padding ->
        val bottomPadding = PaddingValues(bottom = padding.calculateBottomPadding())
        Box(Modifier.fillMaxSize().padding(bottomPadding).consumeWindowInsets(bottomPadding)) {
            GymNavHost(navController)
        }
    }
}

@Composable
private fun BottomBar(route: String?, navController: NavHostController) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab.route == route,
                onClick = {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(tab.title, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
    }
}

@Composable
private fun GymNavHost(navController: NavHostController) {
    val back: () -> Unit = { navController.popBackStack() }
    NavHost(navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenWorkout = { navController.navigate(Routes.workout(it)) { launchSingleTop = true } },
                onOpenDetails = { navController.navigate(Routes.details(it)) },
                onOpenProfile = { navController.navigate(Routes.PROFILE) },
                onCreatePlan = { navController.navigate(Routes.plan(null)) }
            )
        }
        composable(Routes.PLANS) {
            PlansScreen(
                onEdit = { navController.navigate(Routes.plan(it)) },
                onOpenWorkout = { navController.navigate(Routes.workout(it)) { launchSingleTop = true } }
            )
        }
        composable(Routes.PLAN) { entry ->
            PlanEditScreen(planId = entry.arguments?.getString("id"), onBack = back)
        }
        composable(Routes.EXERCISES) {
            ExercisesScreen(
                onOpen = { navController.navigate(Routes.exercise(it)) },
                onOpenCatalog = { navController.navigate(Routes.CATALOG) }
            )
        }
        composable(Routes.CATALOG) { CatalogScreen(onBack = back) }
        composable(Routes.EXERCISE) { entry ->
            ExerciseScreen(exerciseId = entry.arguments?.getString("id").orEmpty(), onBack = back)
        }
        composable(Routes.WORKOUT) { entry ->
            WorkoutScreen(
                workoutId = entry.arguments?.getString("id").orEmpty(),
                onBack = back,
                onFinished = { id ->
                    navController.popBackStack()
                    navController.navigate(Routes.details(id))
                }
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onOpen = { navController.navigate(Routes.details(it)) })
        }
        composable(Routes.DETAILS) { entry ->
            WorkoutDetailsScreen(workoutId = entry.arguments?.getString("id").orEmpty(), onBack = back)
        }
        composable(Routes.PROGRESS) { ProgressScreen() }
        composable(Routes.PROFILE) { ProfileScreen(onBack = back) }
    }
}
