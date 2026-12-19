package io.github.cyberseclab.geovault.ui.screens.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import io.github.cyberseclab.geovault.R
import io.github.cyberseclab.geovault.ui.theme.LocalIsDark
import io.github.cyberseclab.geovault.ui.theme.geoVaultBackground
import io.github.cyberseclab.geovault.ui.theme.geoVaultCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupRestoreScreen(
    onBack: () -> Unit,
    viewModel: BackupRestoreViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val lastBackupAt by viewModel.lastBackupAt.collectAsState()
    val isDark = LocalIsDark.current

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        uri?.let { viewModel.createBackupToUri(it) }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.loadBackupForRestore(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.backup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        containerColor = Color.Transparent,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .geoVaultBackground(isDark),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                uiState.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                uiState.createdManifest?.let { m ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.backup_created_success,
                                m.placeCount,
                                m.visitCount,
                                m.photoCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                uiState.restoreResult?.let { res ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.backup_restored_success,
                                res.placesRestored,
                                res.visitsRestored,
                                res.photosRestored,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // ── Create Backup Section ────────────────────────────────────
                Text(
                    text = stringResource(R.string.backup_create_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .geoVaultCard(isDark, cornerRadius = 16.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val lastBackupText = lastBackupAt?.let { ts ->
                        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ts))
                        stringResource(R.string.backup_last_at, fmt)
                    } ?: stringResource(R.string.backup_never)

                    Text(
                        text = lastBackupText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.backup_include_photos),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.backup_include_photos_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.includePhotos,
                            onCheckedChange = viewModel::setIncludePhotos,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.backup_encrypt_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.backup_encrypt_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.encryptBackup,
                            onCheckedChange = viewModel::setEncryptBackup,
                        )
                    }

                    if (uiState.encryptBackup) {
                        OutlinedTextField(
                            value = uiState.backupPassword,
                            onValueChange = viewModel::onBackupPasswordChange,
                            label = { Text(stringResource(R.string.backup_password_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = uiState.backupPasswordConfirm,
                            onValueChange = viewModel::onBackupPasswordConfirmChange,
                            label = { Text(stringResource(R.string.backup_password_confirm_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            isError = uiState.backupPasswordConfirm.isNotEmpty() &&
                                uiState.backupPassword != uiState.backupPasswordConfirm,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = stringResource(R.string.backup_password_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            val suffix = if (uiState.encryptBackup) ".geovault.enc" else ".geovault"
                            createBackupLauncher.launch("geovault_backup_$stamp$suffix")
                        },
                        enabled = uiState.canCreateBackup,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (uiState.isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                if (uiState.encryptBackup) Icons.Outlined.Lock else Icons.Outlined.Backup,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.backup_create_button))
                        }
                    }
                }

                // ── Restore Backup Section ───────────────────────────────────
                Text(
                    text = stringResource(R.string.backup_restore_section),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .geoVaultCard(isDark, cornerRadius = 16.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.backup_restore_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.backup_restore_button))
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // ── Password prompt for encrypted backups ────────────────────────────────
    if (uiState.pendingRestoreEncrypted) {
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialogs,
            title = { Text(stringResource(R.string.backup_unlock_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.backup_unlock_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = uiState.restorePassword,
                        onValueChange = viewModel::onRestorePasswordChange,
                        label = { Text(stringResource(R.string.backup_password_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::unlockEncryptedRestore,
                    enabled = uiState.restorePassword.isNotEmpty() && !uiState.isBusy,
                ) {
                    Text(stringResource(R.string.applock_unlock_action))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestoreDialogs) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    // ── Restore manifest confirmation dialog ─────────────────────────────────
    uiState.pendingRestoreManifest?.let { manifest ->
        val dateText = if (manifest.createdAt > 0L) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(manifest.createdAt))
        } else {
            "—"
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissRestoreDialogs,
            title = { Text(stringResource(R.string.backup_confirm_restore_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.backup_confirm_restore_summary,
                        dateText,
                        manifest.placeCount,
                        manifest.visitCount,
                        manifest.photoCount,
                        manifest.categoryCount,
                        manifest.tagCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmRestore) {
                    Text(stringResource(R.string.backup_confirm_restore_action))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissRestoreDialogs) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }
}
