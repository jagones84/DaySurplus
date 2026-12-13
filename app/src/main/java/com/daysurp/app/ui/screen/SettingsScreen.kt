package com.daysurp.app.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.daysurp.app.R
import com.daysurp.app.data.backup.ImportMode
import com.daysurp.app.domain.model.ThemeMode
import com.daysurp.app.ui.viewmodel.CounterViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(viewModel: CounterViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val maxHistoryDays by viewModel.maxHistoryDays.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    var maxHistoryDaysText by remember { mutableStateOf("") }
    var showSavedMessage by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var backupResultMessage by remember { mutableStateOf<String?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(maxHistoryDays) {
        if (maxHistoryDaysText.isBlank()) {
            maxHistoryDaysText = maxHistoryDays.toString()
        }
    }

    val parsedMaxHistoryDays = maxHistoryDaysText.toIntOrNull()?.takeIf { it > 0 }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                backupResultMessage = runCatching {
                    withContext(Dispatchers.IO) {
                        val json = viewModel.exportBackupJson()
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Cannot open output stream")
                        output.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                            stream.flush()
                        }
                    }
                    context.getString(R.string.backup_exported)
                }.getOrElse {
                    context.getString(R.string.backup_export_failed, it.message ?: "unknown")
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                backupResultMessage = runCatching {
                    withContext(Dispatchers.IO) {
                        val csv = viewModel.exportCsv()
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Cannot open output stream")
                        output.use { stream ->
                            stream.write(csv.toByteArray(Charsets.UTF_8))
                            stream.flush()
                        }
                    }
                    context.getString(R.string.backup_exported)
                }.getOrElse {
                    context.getString(R.string.backup_export_failed, it.message ?: "unknown")
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri
        }
    }

    fun performImport(uri: Uri, mode: ImportMode) {
        coroutineScope.launch {
            backupResultMessage = runCatching {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        .orEmpty()
                }
                val error = viewModel.importBackupJson(json, mode)
                if (error == null) {
                    context.getString(R.string.backup_imported)
                } else {
                    context.getString(R.string.backup_import_failed, error)
                }
            }.getOrElse {
                context.getString(R.string.backup_import_failed, it.message ?: "unknown")
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_data_title)) },
            text = { Text(stringResource(R.string.reset_data_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.reset()
                        showResetDialog = false
                    }
                ) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (pendingImportUri != null) {
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.import_choose_mode_title)) },
            text = { Text(stringResource(R.string.import_choose_mode_message)) },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            val uri = pendingImportUri
                            pendingImportUri = null
                            if (uri != null) performImport(uri, ImportMode.REPLACE)
                        }
                    ) {
                        Text(stringResource(R.string.import_replace_all))
                    }
                    TextButton(
                        onClick = {
                            val uri = pendingImportUri
                            pendingImportUri = null
                            if (uri != null) performImport(uri, ImportMode.MERGE)
                        }
                    ) {
                        Text(stringResource(R.string.import_merge))
                    }
                    TextButton(onClick = { pendingImportUri = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }

    if (backupResultMessage != null) {
        AlertDialog(
            onDismissRequest = { backupResultMessage = null },
            title = { Text(stringResource(R.string.backup_title)) },
            text = { Text(backupResultMessage!!) },
            confirmButton = {
                TextButton(onClick = { backupResultMessage = null }) {
                    Text("OK")
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_appearance),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { viewModel.updateThemeMode(mode) },
                            label = { Text(themeModeLabel(mode)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.settings_appearance_hint),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_retention),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = maxHistoryDaysText,
                    onValueChange = {
                        maxHistoryDaysText = it
                        showSavedMessage = false
                    },
                    label = { Text(stringResource(R.string.max_history_days)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (maxHistoryDaysText.isNotBlank() && parsedMaxHistoryDays == null) {
                    Text(
                        text = stringResource(R.string.max_history_days_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.max_history_days_hint),
                    style = MaterialTheme.typography.bodySmall
                )

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    enabled = parsedMaxHistoryDays != null,
                    onClick = {
                        val days = parsedMaxHistoryDays ?: return@Button
                        viewModel.updateMaxHistoryDays(days)
                        showSavedMessage = true
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
                if (showSavedMessage) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.retention_saved),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.settings_section_data),
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = {
                            exportBackupLauncher.launch("day-surp-backup.json")
                        }
                    ) {
                        Text(stringResource(R.string.export_backup))
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Button(
                        onClick = {
                            importBackupLauncher.launch(arrayOf("application/json"))
                        }
                    ) {
                        Text(stringResource(R.string.import_backup))
                    }
                    Button(
                        onClick = {
                            exportCsvLauncher.launch("day-surp-transactions.csv")
                        }
                    ) {
                        Text(stringResource(R.string.export_csv))
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.reset_all_data))
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        LegalNotice()
    }
}

@Composable
private fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
    ThemeMode.LIGHT -> stringResource(R.string.theme_light)
    ThemeMode.DARK -> stringResource(R.string.theme_dark)
}
