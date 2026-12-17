package ua.kpi.gymtracker.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ua.kpi.gymtracker.data.AccountException
import ua.kpi.gymtracker.data.AccountRepository
import ua.kpi.gymtracker.data.Settings
import ua.kpi.gymtracker.data.SettingsStore
import ua.kpi.gymtracker.ui.AppCard
import ua.kpi.gymtracker.ui.ConfirmDialog
import ua.kpi.gymtracker.ui.ScreenTopBar
import ua.kpi.gymtracker.ui.appViewModel
import ua.kpi.gymtracker.ui.formatDateTime
import ua.kpi.gymtracker.ui.formatTimer

data class OperationState(val running: Boolean = false, val message: String? = null, val isError: Boolean = false)

class ProfileViewModel(private val account: AccountRepository, private val store: SettingsStore) : ViewModel() {

    val settings: StateFlow<Settings?> = store.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val mutableOperation = MutableStateFlow(OperationState())
    val operation: StateFlow<OperationState> = mutableOperation.asStateFlow()

    fun signIn(email: String, password: String, register: Boolean) =
        run("Дані синхронізовано") { account.signIn(email, password, register) }

    fun sync() = run("Дані синхронізовано") { account.sync() }

    fun signOut() = run("Ви вийшли з акаунта") { account.signOut() }

    fun setRestSeconds(seconds: Int) {
        viewModelScope.launch { store.setRestSeconds(seconds) }
    }

    fun setServerUrl(url: String) {
        viewModelScope.launch {
            store.setServerUrl(url.trim())
            mutableOperation.value = OperationState(message = "Адресу сервера збережено")
        }
    }

    private fun run(success: String, block: suspend () -> Unit) {
        if (mutableOperation.value.running) return
        mutableOperation.value = OperationState(running = true)
        viewModelScope.launch {
            mutableOperation.value = try {
                block()
                OperationState(message = success)
            } catch (e: AccountException) {
                OperationState(message = e.message, isError = true)
            }
        }
    }
}

@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val viewModel = appViewModel { ProfileViewModel(it.account, it.settings) }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val operation by viewModel.operation.collectAsStateWithLifecycle()
    val current = settings ?: return

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        ScreenTopBar("Профіль", onBack)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (current.signedIn) {
                AccountCard(current, operation, viewModel::sync, viewModel::signOut)
            } else {
                SignInCard(operation, viewModel::signIn)
            }
            RestCard(current.restSeconds, viewModel::setRestSeconds)
            ServerCard(current.serverUrl, viewModel::setServerUrl)
        }
    }
}

@Composable
private fun OperationMessage(operation: OperationState) {
    val text = if (operation.running) "Зачекайте…" else operation.message ?: return
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (operation.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AccountCard(settings: Settings, operation: OperationState, onSync: () -> Unit, onSignOut: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    AppCard {
        Text("Акаунт", style = MaterialTheme.typography.titleMedium)
        Text(settings.email.orEmpty())
        Text(
            if (settings.lastSyncAt == 0L) "Синхронізації ще не було" else "Остання синхронізація: ${formatDateTime(settings.lastSyncAt)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OperationMessage(operation)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onSync, enabled = !operation.running) { Text("Синхронізувати") }
            TextButton(onClick = { confirm = true }, enabled = !operation.running) { Text("Вийти") }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Вийти з акаунта?",
            text = "Застосунок надішле зміни на сервер і видалить дані тренувань із цього пристрою. Після входу вони повернуться.",
            confirm = "Вийти",
            onConfirm = onSignOut,
            onDismiss = { confirm = false }
        )
    }
}

@Composable
private fun SignInCard(operation: OperationState, onSubmit: (String, String, Boolean) -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val filled = email.isNotBlank() && password.isNotEmpty() && !operation.running
    AppCard {
        Text("Вхід", style = MaterialTheme.typography.titleMedium)
        Text(
            "Акаунт потрібен лише для копії даних на сервері. Усе інше працює без нього.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Електронна пошта") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Пароль, від 8 символів") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        OperationMessage(operation)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onSubmit(email, password, false) }, enabled = filled) { Text("Увійти") }
            OutlinedButton(onClick = { onSubmit(email, password, true) }, enabled = filled) { Text("Створити акаунт") }
        }
    }
}

@Composable
private fun RestCard(selected: Int, onSelect: (Int) -> Unit) {
    AppCard {
        Text("Відпочинок між підходами", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 90, 120, 180).forEach { seconds ->
                FilterChip(
                    selected = seconds == selected,
                    onClick = { onSelect(seconds) },
                    label = { Text(formatTimer(seconds)) }
                )
            }
        }
    }
}

@Composable
private fun ServerCard(url: String, onSave: (String) -> Unit) {
    var text by rememberSaveable(url) { mutableStateOf(url) }
    AppCard {
        Text("Сервер", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("Адреса") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank() && text != url) { Text("Зберегти адресу") }
    }
}
