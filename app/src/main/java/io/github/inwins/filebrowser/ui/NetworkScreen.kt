package io.github.inwins.filebrowser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.inwins.filebrowser.AppState
import io.github.inwins.filebrowser.R
import io.github.inwins.filebrowser.data.FileItem
import io.github.inwins.filebrowser.data.RemoteEntry
import io.github.inwins.filebrowser.data.RemoteCancelledException
import io.github.inwins.filebrowser.data.RemoteFileSystem
import io.github.inwins.filebrowser.data.RemoteFileSystems
import io.github.inwins.filebrowser.data.RemoteTransfer
import io.github.inwins.filebrowser.data.RemoteProfile
import io.github.inwins.filebrowser.data.SmbShareEnumerator
import io.github.inwins.filebrowser.data.RemoteAuthMethod
import io.github.inwins.filebrowser.data.RemoteProtocol
import io.github.inwins.filebrowser.data.SortField
import io.github.inwins.filebrowser.data.SortOrder
import io.github.inwins.filebrowser.data.SortSpec
import io.github.inwins.filebrowser.stream.RemoteStreamServer
import io.github.inwins.filebrowser.stream.RemoteStreamService
import io.github.inwins.filebrowser.stream.StreamRegistry
import io.github.inwins.filebrowser.util.MimeTypes
import io.github.inwins.filebrowser.util.Format
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class RemoteTask(
    val title: String,
    val total: Long,
    val done: Long,
    val detail: String,
    val cancellable: Boolean,
    val speedBytesPerSecond: Long = 0L,
    val etaSeconds: Long = -1L,
) {
    val fraction: Float?
        get() = if (total > 0) (done.toDouble() / total).toFloat().coerceIn(0f, 1f) else null

    val percent: Int
        get() = ((fraction ?: 0f) * 100).toInt()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkScreen(state: AppState) {
    var showDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<RemoteProfile?>(null) }
    var menuProfile by remember { mutableStateOf<RemoteProfile?>(null) }
    var deleteProfile by remember { mutableStateOf<RemoteProfile?>(null) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.tab_network)) },
            actions = {
                IconButton(onClick = {
                    editingProfile = null
                    showDialog = true
                }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.network_add))
                }
            },
        )
        Box(Modifier.weight(1f)) {
            if (state.remoteProfiles.isEmpty()) {
                EmptyState(
                    Icons.Filled.Cloud,
                    stringResource(R.string.network_empty),
                    Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp, top = 8.dp),
                ) {
                    items(state.remoteProfiles, key = { it.id }) { profile ->
                        RemoteProfileCard(
                            profile = profile,
                            onClick = {
                                if (profile.protocol == RemoteProtocol.SMB && profile.share.isBlank()) {
                                    state.navigate(Screen.RemoteShares(profile.id))
                                } else {
                                    state.navigate(
                                        Screen.RemoteBrowser(profile.id, profile.rootPath.ifBlank { "/" })
                                    )
                                }
                            },
                            onMore = { menuProfile = profile },
                        )
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = {
                    editingProfile = null
                    showDialog = true
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.network_add)) },
            )
        }
    }

    if (showDialog) {
        RemoteProfileDialog(
            initial = editingProfile,
            onSave = { state.saveRemoteProfile(it) },
            onDismiss = { showDialog = false },
        )
    }

    menuProfile?.let { profile ->
        ActionSheet(
            title = profile.name,
            actions = listOf(
                SheetAction(
                    label = stringResource(R.string.network_edit),
                    icon = Icons.Filled.Edit,
                    onClick = {
                        editingProfile = profile
                        showDialog = true
                    },
                ),
                SheetAction(
                    label = stringResource(R.string.network_delete),
                    icon = Icons.Filled.Delete,
                    destructive = true,
                    onClick = { deleteProfile = profile },
                ),
            ),
            onDismiss = { menuProfile = null },
        )
    }

    deleteProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { deleteProfile = null },
            title = { Text(stringResource(R.string.network_delete)) },
            text = { Text(stringResource(R.string.network_delete_confirm, profile.name)) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteRemoteProfile(profile.id)
                    deleteProfile = null
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteProfile = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun RemoteProfileCard(profile: RemoteProfile, onClick: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (profile.protocol == RemoteProtocol.SMB) Icons.Filled.FolderShared else Icons.Filled.Dns,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                profile.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${profile.protocol} · ${profile.host}:${profile.port}" +
                    if (profile.protocol == RemoteProtocol.SMB && profile.share.isNotBlank()) "/${profile.share}" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                profile.rootPath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1,
            )
        }
        IconButton(onClick = onMore) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RemoteProfileDialog(
    initial: RemoteProfile?,
    onSave: (RemoteProfile) -> Unit,
    onDismiss: () -> Unit,
) {
    var protocol by remember(initial) { mutableStateOf(initial?.protocol ?: RemoteProtocol.SMB) }
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var host by remember(initial) { mutableStateOf(initial?.host.orEmpty()) }
    var port by remember(initial) { mutableStateOf((initial?.port ?: 445).toString()) }
    var username by remember(initial) { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember(initial) { mutableStateOf(initial?.password.orEmpty()) }
    var domain by remember(initial) { mutableStateOf(initial?.domain.orEmpty()) }
    var share by remember(initial) { mutableStateOf(initial?.share.orEmpty()) }
    var rootPath by remember(initial) { mutableStateOf(initial?.rootPath ?: "/") }
    var authMethod by remember(initial) { mutableStateOf(initial?.authMethod ?: RemoteAuthMethod.PASSWORD) }
    var privateKeyPath by remember(initial) { mutableStateOf(initial?.privateKeyPath.orEmpty()) }
    var keyPassphrase by remember(initial) { mutableStateOf(initial?.keyPassphrase.orEmpty()) }
    var hostKeyFingerprint by remember(initial) { mutableStateOf(initial?.hostKeyFingerprint.orEmpty()) }
    var guest by remember(initial) { mutableStateOf(initial?.guest == true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }
    var advanced by remember(initial) { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hostRequired = stringResource(R.string.network_host_required)
    val invalidPort = stringResource(R.string.network_invalid_port)
    val keyRequired = stringResource(R.string.network_key_required)
    val keyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val displayName = runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull() ?: "private_key"
            val dir = File(context.filesDir, "remote_keys").apply { mkdirs() }
            val destination = File(
                dir,
                displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "private_key" },
            )
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                }
                true
            }.getOrDefault(false)
            if (copied) privateKeyPath = destination.absolutePath
        }
    }

    fun buildProfile(): RemoteProfile? {
        val parsedPort = port.toIntOrNull()
        error = when {
            host.isBlank() -> hostRequired
            parsedPort == null || parsedPort !in 1..65535 -> invalidPort
            protocol == RemoteProtocol.SFTP &&
                authMethod == RemoteAuthMethod.KEY && privateKeyPath.isBlank() -> keyRequired
            else -> null
        }
        if (error != null || parsedPort == null) return null
        val trimmedHost = host.trim()
        val trimmedShare = share.trim()
        val useGuest = protocol == RemoteProtocol.SMB && guest
        val useKey = protocol == RemoteProtocol.SFTP && authMethod == RemoteAuthMethod.KEY
        val generatedName = if (trimmedShare.isNotBlank()) "$trimmedHost/$trimmedShare" else trimmedHost
        return RemoteProfile(
            id = initial?.id ?: UUID.randomUUID().toString(),
            name = name.ifBlank { generatedName },
            protocol = protocol,
            host = trimmedHost,
            port = parsedPort,
            username = if (useGuest) "" else username.trim(),
            password = if (useGuest || useKey) "" else password,
            domain = if (protocol == RemoteProtocol.SMB && !useGuest) domain.trim() else "",
            share = if (protocol == RemoteProtocol.SMB) trimmedShare else "",
            rootPath = rootPath.trim().ifBlank { "/" },
            authMethod = if (protocol == RemoteProtocol.SFTP) authMethod else RemoteAuthMethod.PASSWORD,
            privateKeyPath = if (protocol == RemoteProtocol.SFTP) privateKeyPath else "",
            keyPassphrase = if (protocol == RemoteProtocol.SFTP) keyPassphrase else "",
            hostKeyFingerprint = if (protocol == RemoteProtocol.SFTP) hostKeyFingerprint.trim() else "",
            guest = useGuest,
        )
    }

    fun testConnection() {
        val candidate = buildProfile() ?: return
        testing = true
        testResult = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (candidate.protocol == RemoteProtocol.SMB && candidate.share.isBlank()) {
                        SmbShareEnumerator.list(candidate)
                    } else {
                        RemoteFileSystems.open(candidate).use { system ->
                            system.list(candidate.rootPath.ifBlank { "/" })
                        }
                    }
                }
            }
            testing = false
            result.onSuccess {
                testOk = true
                testResult = context.getString(R.string.network_connection_ok)
            }.onFailure {
                testOk = false
                testResult = it.message ?: context.getString(R.string.network_connection_failed)
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (protocol == RemoteProtocol.SMB) Icons.Filled.FolderShared else Icons.Filled.Dns,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        stringResource(if (initial == null) R.string.network_add else R.string.network_edit),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        if (protocol == RemoteProtocol.SMB) "SMB / SMB2 / SMB3" else "SFTP / SSH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RemoteProtocol.entries.forEach { value ->
                    FilterChip(
                        selected = protocol == value,
                        onClick = {
                            if (protocol != value) {
                                if (port == "445" || port == "22") {
                                    port = if (value == RemoteProtocol.SMB) "445" else "22"
                                }
                                protocol = value
                                error = null
                                testResult = null
                            }
                        },
                        label = { Text(value.name) },
                        leadingIcon = {
                            Icon(
                                if (value == RemoteProtocol.SMB) Icons.Filled.FolderShared else Icons.Filled.Dns,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }

            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it; testResult = null },
                    label = { Text(stringResource(R.string.network_host)) },
                    placeholder = { Text("192.168.1.10") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Dns, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (protocol == RemoteProtocol.SFTP) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemoteAuthMethod.entries.forEach { method ->
                            FilterChip(
                                selected = authMethod == method,
                                onClick = {
                                    authMethod = method
                                    testResult = null
                                },
                                label = {
                                    Text(
                                        when (method) {
                                            RemoteAuthMethod.PASSWORD -> stringResource(R.string.network_password)
                                            RemoteAuthMethod.KEY -> stringResource(R.string.network_key)
                                        }
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        if (method == RemoteAuthMethod.KEY) Icons.Filled.Key else Icons.Filled.Person,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                if (!(protocol == RemoteProtocol.SMB && guest)) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; testResult = null },
                        label = { Text(stringResource(R.string.network_username)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    if (protocol == RemoteProtocol.SFTP && authMethod == RemoteAuthMethod.KEY) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Key,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (privateKeyPath.isBlank()) stringResource(R.string.network_no_key)
                                else File(privateKeyPath).name,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(onClick = { keyLauncher.launch(arrayOf("*/*")) }) {
                                Text(stringResource(R.string.network_select_key))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = keyPassphrase,
                            onValueChange = { keyPassphrase = it; testResult = null },
                            label = { Text(stringResource(R.string.network_key_passphrase)) },
                            visualTransformation = if (showPassword) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null,
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; testResult = null },
                            label = { Text(stringResource(R.string.network_password)) },
                            visualTransformation = if (showPassword) VisualTransformation.None
                            else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null,
                                    )
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { advanced = !advanced }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.network_advanced),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.weight(1f))
                    Icon(
                        if (advanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (advanced) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = port,
                            onValueChange = { port = it.filter(Char::isDigit) },
                            label = { Text(stringResource(R.string.network_port)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(108.dp),
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(stringResource(R.string.network_name)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (protocol == RemoteProtocol.SMB) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = share,
                            onValueChange = { share = it; testResult = null },
                            label = { Text(stringResource(R.string.network_share)) },
                            placeholder = { Text("public") },
                            supportingText = { Text(stringResource(R.string.network_share_hint)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = domain,
                            onValueChange = { domain = it; testResult = null },
                            label = { Text(stringResource(R.string.network_domain)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.network_guest))
                                Text(
                                    stringResource(R.string.network_guest_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = guest, onCheckedChange = { guest = it; testResult = null })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = rootPath,
                        onValueChange = { rootPath = it; testResult = null },
                        label = { Text(stringResource(R.string.network_root_path)) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (protocol == RemoteProtocol.SFTP) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = hostKeyFingerprint,
                            onValueChange = { hostKeyFingerprint = it; testResult = null },
                            label = { Text(stringResource(R.string.network_host_fingerprint)) },
                            placeholder = { Text("SHA256:...") },
                            supportingText = { Text(stringResource(R.string.network_fingerprint_hint)) },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Filled.Fingerprint, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (error != null) {
                Text(
                    error ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (testing || testResult != null) {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.network_testing), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            testResult ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testOk) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { testConnection() },
                    enabled = !testing,
                ) {
                    Text(stringResource(R.string.network_test_connection))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
                Button(onClick = {
                    val profile = buildProfile() ?: return@Button
                    onSave(profile)
                    onDismiss()
                }) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemoteBrowserScreen(state: AppState, screen: Screen.RemoteBrowser) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = state.remoteProfile(screen.profileId)
    if (profile == null) {
        LaunchedEffect(Unit) { state.back() }
        return
    }

    var fs by remember(profile.id) { mutableStateOf<RemoteFileSystem?>(null) }
    var entries by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var currentPath by remember { mutableStateOf(screen.path.ifBlank { "/" }) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var connectTick by remember { mutableIntStateOf(0) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var task by remember { mutableStateOf<RemoteTask?>(null) }
    var cancelRequested by remember { mutableStateOf(false) }
    var menuEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var renameEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var deleteEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var propertiesEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var showNewFolder by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showDeleteSelected by remember { mutableStateOf(false) }
    var showSelectionMore by remember { mutableStateOf(false) }
    var hashEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var markerEntry by remember { mutableStateOf<RemoteEntry?>(null) }
    var thumbUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var remoteSort by remember { mutableStateOf(SortSpec()) }
    var showRemoteSort by remember { mutableStateOf(false) }

    fun goUp() {
        if (currentPath == "/") {
            state.back()
        } else {
            currentPath = RemoteFileSystems.parent(currentPath)
        }
    }

    BackHandler {
        if (selected.isNotEmpty()) selected = emptySet() else goUp()
    }
    LaunchedEffect(currentPath) { selected = emptySet() }

    fun beginTask(title: String, total: Long, detail: String, cancellable: Boolean = total > 0) {
        cancelRequested = false
        task = RemoteTask(title, total, 0, detail, cancellable)
    }

    fun finishTask(message: String?) {
        task = null
        cancelRequested = false
        if (message != null) state.showMessage(message)
    }

    fun isBusy(): Boolean {
        if (task == null) return false
        state.showMessage(context.getString(R.string.operation_busy))
        return true
    }

    val uploadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val system = fs
        if (system != null && uris.isNotEmpty() && !isBusy()) {
            scope.launch {
                beginTask(context.getString(R.string.network_uploading), 0, context.getString(R.string.network_preparing), cancellable = true)
                val tempDir = File(context.cacheDir, "remote_upload").apply { mkdirs() }
                val prepared = mutableListOf<Pair<File, String>>()
                withContext(Dispatchers.IO) {
                    for (uri in uris) {
                        if (cancelRequested) break
                        val original = state.repository.displayName(uri)
                            ?: "upload_${System.currentTimeMillis()}"
                        val temp = File(tempDir, "${System.currentTimeMillis()}_$original")
                        if (state.repository.copyUriToFile(uri, temp)) {
                            prepared.add(temp to original)
                        }
                    }
                }
                if (cancelRequested) {
                    prepared.forEach { it.first.delete() }
                    finishTask(context.getString(R.string.operation_cancelled))
                    return@launch
                }
                if (prepared.isEmpty()) {
                    finishTask(context.getString(R.string.network_upload_failed))
                    return@launch
                }
                val total = prepared.sumOf { it.first.length() }
                task = task?.copy(total = total)
                var success = 0
                var uploaded = 0L
                withContext(Dispatchers.IO) {
                    for ((temp, original) in prepared) {
                        if (cancelRequested) break
                        task = task?.copy(detail = original)
                        val base = uploaded
                        val destName = uniqueRemoteName(system, currentPath, original)
                        var lastTime = System.currentTimeMillis()
                        var lastDone = 0L
                        val ok = try {
                            system.upload(
                                temp,
                                RemoteFileSystems.join(currentPath, destName),
                                onBytes = { done ->
                                    val now = System.currentTimeMillis()
                                    val elapsed = (now - lastTime).coerceAtLeast(1)
                                    val speed = ((done - lastDone).coerceAtLeast(0) * 1000L) / elapsed
                                    val currentDone = (base + done).coerceAtMost(total)
                                    val eta = if (speed > 0 && total > currentDone) (total - currentDone) / speed else -1L
                                    lastTime = now
                                    lastDone = done
                                    task = task?.copy(
                                        done = currentDone,
                                        speedBytesPerSecond = speed,
                                        etaSeconds = eta,
                                    )
                                },
                                shouldContinue = { !cancelRequested },
                            )
                            true
                        } catch (_: RemoteCancelledException) {
                            false
                        } catch (_: Exception) {
                            false
                        }
                        if (ok) success++
                        uploaded += temp.length()
                        task = task?.copy(done = uploaded.coerceAtMost(total))
                        temp.delete()
                    }
                }
                prepared.forEach { it.first.delete() }
                val cancelled = cancelRequested
                refreshTick++
                finishTask(
                    if (cancelled) context.getString(R.string.operation_cancelled)
                    else context.getString(
                        if (success > 0) R.string.network_uploaded else R.string.network_upload_failed,
                        success,
                    )
                )
            }
        }
    }

    fun playRemoteAudio(entry: RemoteEntry, media: FileItem) {
        val mime = media.mime ?: "audio/*"
        val token = StreamRegistry.register(
            profileId = profile.id,
            remotePath = entry.path,
            name = entry.name,
            mime = mime,
            size = entry.size,
        )
        val port = runCatching { RemoteStreamServer.start(context) }.getOrElse {
            state.showMessage(context.getString(R.string.stream_start_failed))
            return
        }
        RemoteStreamService.start(context)
        val cacheKey = "remote:${profile.id}:${entry.path}:${entry.size}:${entry.lastModified}"
        val streamItem = media.copy(
            path = "",
            contentUri = null,
            streamUrl = "http://127.0.0.1:$port/stream/$token",
            streamCacheKey = cacheKey,
            remote = true,
        )
        state.playAudio(streamItem, listOf(streamItem))
        state.launchBackground {
            val base = entry.name
                .substringBeforeLast('.')
                .substringAfterLast('/')
                .ifBlank { "file" }
            val parentPath = RemoteFileSystems.parent(entry.path)
            val lrcSystem = withContext(Dispatchers.IO) {
                runCatching { RemoteFileSystems.open(profile) }.getOrNull()
            } ?: return@launchBackground
            try {
                val lrc = withContext(Dispatchers.IO) {
                    runCatching {
                        lrcSystem.list(parentPath).firstOrNull {
                            !it.isDirectory &&
                                it.name.endsWith(".lrc", ignoreCase = true) &&
                                it.name.substringBeforeLast('.').equals(base, ignoreCase = true)
                        }
                    }.getOrNull()
                } ?: return@launchBackground
                val cacheDir = File(
                    File(context.cacheDir, "remote_lyrics/${profile.id.hashCode()}"),
                    abs(entry.path.hashCode()).toString(),
                ).apply { mkdirs() }
                val destination = File(cacheDir, "$base.lrc")
                val ok = destination.exists() || withContext(Dispatchers.IO) {
                    runCatching { lrcSystem.download(lrc.path, destination, -1L) }.isSuccess
                }
                if (ok) state.audioPlayer.attachLyrics(cacheKey, destination.path)
            } finally {
                runCatching { lrcSystem.close() }
            }
        }
    }

    fun openEntry(entry: RemoteEntry) {
        if (entry.isDirectory) {
            currentPath = entry.path
            return
        }
        val system = fs ?: return
        val media = entry.toFileItem()
        if (media.isAudio) {
            playRemoteAudio(entry, media)
            return
        }
        if (isBusy()) return
        scope.launch {
            beginTask(context.getString(R.string.network_downloading), entry.size, entry.name)
            val cacheDir = File(
                File(context.cacheDir, "remote/${profile.id.hashCode()}"),
                abs(entry.path.hashCode()).toString(),
            ).apply { mkdirs() }
            val dest = File(cacheDir, entry.name)
            var lastReported = -1L
            var lastTime = System.currentTimeMillis()
            var lastDone = 0L
            val step = if (entry.size > 0) (entry.size / 100).coerceAtLeast(32 * 1024) else 64 * 1024
            val ok = withContext(Dispatchers.IO) {
                try {
                    system.download(
                        entry.path,
                        dest,
                        entry.size,
                        onBytes = { done ->
                            if (done - lastReported >= step || done >= entry.size) {
                                lastReported = done
                                val now = System.currentTimeMillis()
                                val elapsed = (now - lastTime).coerceAtLeast(1)
                                val speed = ((done - lastDone).coerceAtLeast(0) * 1000L) / elapsed
                                val eta = if (speed > 0 && entry.size > done) (entry.size - done) / speed else -1L
                                lastTime = now
                                lastDone = done
                                task = task?.copy(
                                    done = done,
                                    speedBytesPerSecond = speed,
                                    etaSeconds = eta,
                                )
                            }
                        },
                        shouldContinue = { !cancelRequested },
                    )
                    true
                } catch (_: RemoteCancelledException) {
                    false
                } catch (_: Exception) {
                    false
                }
            }
            val cancelled = cancelRequested
            if (!ok || cancelled) {
                dest.delete()
                finishTask(
                    context.getString(
                        if (cancelled) R.string.operation_cancelled else R.string.network_download_failed
                    )
                )
                return@launch
            }
            finishTask(null)
            val local = state.repository.toItem(dest).copy(name = entry.name)
            state.openItem(local, addToRecent = false)
        }
    }

    fun downloadToDevice(entry: RemoteEntry) {
        val system = fs ?: return
        if (isBusy()) return
        scope.launch {
            beginTask(context.getString(R.string.network_downloading), entry.size, entry.name)
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val dest = io.github.inwins.filebrowser.data.FileOps.uniqueFile(File(dir, entry.name))
            var lastReported = -1L
            var lastTime = System.currentTimeMillis()
            var lastDone = 0L
            val step = if (entry.size > 0) (entry.size / 100).coerceAtLeast(32 * 1024) else 64 * 1024
            val ok = withContext(Dispatchers.IO) {
                try {
                    system.download(
                        entry.path,
                        dest,
                        entry.size,
                        onBytes = { done ->
                            if (done - lastReported >= step || done >= entry.size) {
                                lastReported = done
                                val now = System.currentTimeMillis()
                                val elapsed = (now - lastTime).coerceAtLeast(1)
                                val speed = ((done - lastDone).coerceAtLeast(0) * 1000L) / elapsed
                                val eta = if (speed > 0 && entry.size > done) (entry.size - done) / speed else -1L
                                lastTime = now
                                lastDone = done
                                task = task?.copy(
                                    done = done,
                                    speedBytesPerSecond = speed,
                                    etaSeconds = eta,
                                )
                            }
                        },
                        shouldContinue = { !cancelRequested },
                    )
                    true
                } catch (_: RemoteCancelledException) {
                    false
                } catch (_: Exception) {
                    false
                }
            }
            val cancelled = cancelRequested
            if (ok && !cancelled) {
                state.repository.scan(listOf(dest))
                finishTask(context.getString(R.string.network_downloaded, dest.name))
            } else {
                dest.delete()
                finishTask(
                    context.getString(
                        if (cancelled) R.string.operation_cancelled else R.string.network_download_failed
                    )
                )
            }
        }
    }

    fun toggleSelection(path: String) {
        selected = if (path in selected) selected - path else selected + path
    }

    fun startStream(entry: RemoteEntry, copyUrl: Boolean) {
        if (entry.isDirectory) return
        val media = entry.toFileItem()
        if (!media.isAudio && !media.isVideo) return
        val mime = media.mime ?: if (media.isVideo) "video/*" else if (media.isAudio) "audio/*" else "*/*"
        val token = StreamRegistry.register(
            profileId = profile.id,
            remotePath = entry.path,
            name = entry.name,
            mime = mime,
            size = entry.size,
        )
        val port = runCatching { RemoteStreamServer.start(context) }.getOrElse {
            state.showMessage(context.getString(R.string.stream_start_failed))
            return
        }
        RemoteStreamService.start(context)
        val url = "http://127.0.0.1:$port/stream/$token"
        if (copyUrl) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newPlainText(entry.name, url))
            state.showMessage(context.getString(R.string.stream_url_copied))
        } else {
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(Uri.parse(url), mime)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(
                    Intent.createChooser(intent, context.getString(R.string.stream_chooser))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure {
                state.showMessage(context.getString(R.string.open_failed))
            }
        }
    }

    fun deleteSelected(items: List<RemoteEntry>) {
        val system = fs ?: return
        if (items.isEmpty()) return
        if (isBusy()) return
        scope.launch {
            beginTask(
                context.getString(R.string.delete_progress),
                0,
                context.getString(R.string.items_count, items.size),
                cancellable = true,
            )
            var success = 0
            withContext(Dispatchers.IO) {
                for (entry in items) {
                    if (cancelRequested) break
                    task = task?.copy(detail = entry.name)
                    if (runCatching { system.delete(entry.path, entry.isDirectory) }.isSuccess) {
                        success++
                    }
                }
            }
            val cancelled = cancelRequested
            refreshTick++
            finishTask(
                context.getString(
                    when {
                        cancelled -> R.string.operation_cancelled
                        success > 0 -> R.string.network_deleted
                        else -> R.string.network_delete_failed
                    }
                )
            )
        }
    }

    fun pasteRemoteToRemote(remote: io.github.inwins.filebrowser.data.RemoteClipboard) {
        val target = fs ?: return
        val sourceProfile = state.remoteProfile(remote.profileId)
        if (sourceProfile == null) {
            state.showMessage(context.getString(R.string.network_connection_failed))
            return
        }
        val moving = remote.op == io.github.inwins.filebrowser.data.ClipboardOp.MOVE
        val total = remote.items.sumOf { if (it.isDirectory) 0L else it.size }
        if (isBusy()) return
        scope.launch {
            beginTask(
                context.getString(if (moving) R.string.move_progress else R.string.copy_progress),
                total,
                context.getString(R.string.items_count, remote.items.size),
            )
            val source = withContext(Dispatchers.IO) {
                runCatching { RemoteFileSystems.open(sourceProfile) }.getOrNull()
            }
            if (source == null) {
                finishTask(context.getString(R.string.network_connection_failed))
                return@launch
            }
            var success = 0
            var base = 0L
            try {
                withContext(Dispatchers.IO) {
                    for (entry in remote.items) {
                        if (cancelRequested) break
                        task = task?.copy(detail = entry.name)
                        val entryBase = base
                        val ok = RemoteTransfer.remoteToRemote(
                            source = source,
                            entry = entry,
                            target = target,
                            targetDir = currentPath,
                            onProgress = { done ->
                                task = task?.copy(
                                    done = (entryBase + done).coerceAtMost(
                                        if (total > 0) total else Long.MAX_VALUE
                                    )
                                )
                            },
                            shouldContinue = { !cancelRequested },
                        )
                        if (ok) {
                            success++
                            if (moving) runCatching { source.delete(entry.path, entry.isDirectory) }
                        }
                        base += if (entry.isDirectory) 0 else entry.size
                    }
                }
            } finally {
                runCatching { source.close() }
            }
            val cancelled = cancelRequested
            if (moving && success > 0) state.clearClipboard()
            refreshTick++
            finishTask(
                context.getString(
                    when {
                        cancelled -> R.string.operation_cancelled
                        success > 0 -> if (moving) R.string.moved else R.string.copied
                        else -> R.string.operation_failed
                    },
                    success,
                )
            )
        }
    }

    fun pasteLocalToRemote(clip: io.github.inwins.filebrowser.data.Clipboard) {
        val target = fs ?: return
        val items = clip.items.filter { it.path.isNotBlank() }
        if (items.isEmpty()) {
            state.showMessage(context.getString(R.string.nothing_to_paste))
            return
        }
        val moving = clip.op == io.github.inwins.filebrowser.data.ClipboardOp.MOVE
        val total = items.sumOf { if (it.isDirectory) 0L else File(it.path).length() }
        if (isBusy()) return
        scope.launch {
            beginTask(
                context.getString(if (moving) R.string.move_progress else R.string.copy_progress),
                total,
                context.getString(R.string.items_count, items.size),
            )
            var success = 0
            var base = 0L
            withContext(Dispatchers.IO) {
                for (item in items) {
                    if (cancelRequested) break
                    val source = File(item.path)
                    if (!source.exists()) continue
                    task = task?.copy(detail = source.name)
                    val entryBase = base
                    val ok = RemoteTransfer.localToRemote(
                        source = source,
                        target = target,
                        targetDir = currentPath,
                        onProgress = { done ->
                            task = task?.copy(
                                done = (entryBase + done).coerceAtMost(
                                    if (total > 0) total else Long.MAX_VALUE
                                )
                            )
                        },
                        shouldContinue = { !cancelRequested },
                    )
                    if (ok) {
                        success++
                        if (moving) io.github.inwins.filebrowser.data.FileOps.deleteRecursive(source)
                    }
                    base += if (source.isDirectory) 0 else source.length()
                }
            }
            val cancelled = cancelRequested
            if (moving && success > 0) state.clearClipboard()
            refreshTick++
            finishTask(
                context.getString(
                    when {
                        cancelled -> R.string.operation_cancelled
                        success > 0 -> if (moving) R.string.moved else R.string.copied
                        else -> R.string.operation_failed
                    },
                    success,
                )
            )
        }
    }

    fun pasteHere() {
        val remote = state.remoteClipboard
        if (remote != null) {
            pasteRemoteToRemote(remote)
            return
        }
        val local = state.clipboard
        if (local != null) {
            pasteLocalToRemote(local)
            return
        }
        state.showMessage(context.getString(R.string.nothing_to_paste))
    }

    fun createFolder(name: String) {
        val system = fs ?: return
        if (isBusy()) return
        scope.launch {
            beginTask(context.getString(R.string.processing), 0, name, cancellable = false)
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    system.mkdir(RemoteFileSystems.join(currentPath, name))
                }.isSuccess
            }
            refreshTick++
            finishTask(
                context.getString(
                    if (ok) R.string.network_folder_created else R.string.network_mkdir_failed
                )
            )
        }
    }

    fun deleteRemote(entry: RemoteEntry) {
        val system = fs ?: return
        if (isBusy()) return
        scope.launch {
            beginTask(context.getString(R.string.delete_progress), 0, entry.name, cancellable = false)
            val ok = withContext(Dispatchers.IO) {
                runCatching { system.delete(entry.path, entry.isDirectory) }.isSuccess
            }
            refreshTick++
            finishTask(
                context.getString(if (ok) R.string.network_deleted else R.string.network_delete_failed)
            )
        }
    }

    fun renameRemote(entry: RemoteEntry, newName: String) {
        val system = fs ?: return
        val target = RemoteFileSystems.join(RemoteFileSystems.parent(entry.path), newName)
        if (isBusy()) return
        scope.launch {
            beginTask(context.getString(R.string.rename_progress), 0, entry.name, cancellable = false)
            val ok = withContext(Dispatchers.IO) {
                runCatching { system.rename(entry.path, target) }.isSuccess
            }
            refreshTick++
            finishTask(
                context.getString(if (ok) R.string.network_renamed else R.string.network_rename_failed)
            )
        }
    }

    LaunchedEffect(entries) {
        if (entries.isEmpty()) return@LaunchedEffect
        val media = entries.filter {
            !it.isDirectory && (it.toFileItem().isImage || it.toFileItem().isVideo)
        }
        if (media.isEmpty()) {
            thumbUrls = emptyMap()
            return@LaunchedEffect
        }
        val port = runCatching { RemoteStreamServer.start(context) }.getOrNull()
        if (port == null) return@LaunchedEffect
        thumbUrls = media.associate { entry ->
            val item = entry.toFileItem()
            val mime = item.mime ?: if (item.isVideo) "video/*" else "image/*"
            val token = StreamRegistry.register(
                profileId = profile.id,
                remotePath = entry.path,
                name = entry.name,
                mime = mime,
                size = entry.size,
            )
            entry.path to "http://127.0.0.1:$port/stream/$token"
        }
    }

    LaunchedEffect(profile.id, connectTick) {
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching { RemoteFileSystems.open(profile) }
        }
        result.onSuccess { fs = it }.onFailure {
            error = it.message ?: context.getString(R.string.network_connection_failed)
            loading = false
        }
    }

    val currentFs = fs
    DisposableEffect(currentFs) {
        onDispose { currentFs?.close() }
    }

    LaunchedEffect(fs, currentPath, refreshTick) {
        val system = fs ?: return@LaunchedEffect
        loading = true
        error = null
        val result = withContext(Dispatchers.IO) {
            runCatching { system.list(currentPath) }
        }
        result.onSuccess {
            entries = it
            loading = false
        }.onFailure {
            error = it.message ?: context.getString(R.string.network_connection_failed)
            loading = false
        }
    }

    val selectedEntries = entries.filter { it.path in selected }
    val sortedEntries = remember(entries, remoteSort) { sortRemoteEntries(entries, remoteSort) }
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        if (selected.isNotEmpty()) {
            SelectionActionBar(
                count = selected.size,
                onClose = { selected = emptySet() },
                onCopy = {
                    state.setRemoteClipboard(
                        io.github.inwins.filebrowser.data.ClipboardOp.COPY,
                        profile.id,
                        selectedEntries,
                    )
                    selected = emptySet()
                },
                onCut = {
                    state.setRemoteClipboard(
                        io.github.inwins.filebrowser.data.ClipboardOp.MOVE,
                        profile.id,
                        selectedEntries,
                    )
                    selected = emptySet()
                },
                onDelete = { showDeleteSelected = true },
                onMore = { showSelectionMore = true },
            )
        } else {
        TopAppBar(
            navigationIcon = {
                IconButton(onClick = { goUp() }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            },
            title = {
                Column {
                    Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${profile.protocol} · ${profile.host}:${profile.port}" +
                            if (profile.protocol == RemoteProtocol.SMB && profile.share.isNotBlank()) "/${profile.share}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            },
            actions = {
                if (profile.protocol == RemoteProtocol.SMB && profile.share.isNotBlank()) {
                    IconButton(onClick = { state.navigate(Screen.RemoteShares(profile.id)) }) {
                        Icon(
                            Icons.Filled.FolderShared,
                            contentDescription = stringResource(R.string.network_switch_share),
                        )
                    }
                }
                IconButton(onClick = { state.navigate(Screen.Browser(state.lastBrowserPath)) }) {
                    Icon(Icons.Filled.Smartphone, contentDescription = stringResource(R.string.switch_to_local))
                }
                IconButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }) {
                    Icon(Icons.Filled.UploadFile, contentDescription = stringResource(R.string.network_upload))
                }
                IconButton(onClick = { refreshTick++ }) {
                    Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
                }
                IconButton(onClick = { showRemoteSort = true }) {
                    Icon(Icons.Filled.Sort, contentDescription = stringResource(R.string.sort))
                }
                IconButton(onClick = { showNewFolder = true }) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = stringResource(R.string.new_folder))
                }
            },
        )
        }
        RemoteBreadcrumb(
            path = currentPath,
            rootLabel = if (profile.protocol == RemoteProtocol.SMB) profile.share.ifBlank { "/" }
            else stringResource(R.string.network_root),
            onNavigate = { currentPath = it },
        )

        Box(Modifier.weight(1f)) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.network_loading))
                    }
                }
                error != null -> Column(
                    Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Filled.Cloud,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        error ?: "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { connectTick++ }) {
                        Text(stringResource(R.string.network_retry))
                    }
                }
                entries.isEmpty() -> EmptyState(
                    Icons.Filled.Folder,
                    stringResource(R.string.empty_folder),
                    Modifier.fillMaxSize(),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(sortedEntries, key = { it.path }) { entry ->
                        val item = entry.toFileItem()
                        FileRow(
                            item = item.copy(thumbnailUrl = thumbUrls[entry.path]),
                            marker = state.markerForRemote(profile.id, entry.path),
                            showPath = false,
                            selectionMode = selected.isNotEmpty(),
                            selected = entry.path in selected,
                            onClick = {
                                if (selected.isNotEmpty()) {
                                    toggleSelection(entry.path)
                                } else if (entry.isDirectory) {
                                    currentPath = entry.path
                                } else {
                                    menuEntry = entry
                                }
                            },
                            onLongClick = { toggleSelection(entry.path) },
                        )
                    }
                }
            }
        }
        val clipCount = state.remoteClipboard?.items?.size ?: state.clipboard?.items?.size ?: 0
        if (selected.isEmpty() && clipCount > 0) {
            ClipboardBar(
                count = clipCount,
                onPaste = { pasteHere() },
                onClear = { state.clearClipboard() },
                sourceLabel = if (state.remoteClipboard != null) {
                    stringResource(R.string.clipboard_from_network)
                } else {
                    stringResource(R.string.clipboard_from_local)
                },
                switchLabel = stringResource(R.string.switch_to_local),
                onSwitch = { state.navigate(Screen.Browser(state.lastBrowserPath)) },
            )
        }
    }

    menuEntry?.let { entry ->
        RemoteEntryActionsDialog(
            entry = entry,
            onOpen = { openEntry(entry) },
            onStream = { startStream(entry, copyUrl = false) },
            onCopyStream = { startStream(entry, copyUrl = true) },
            onHash = { hashEntry = entry },
            onMarker = { markerEntry = entry },
            onDownload = { downloadToDevice(entry) },
            onRename = { renameEntry = entry },
            onProperties = { propertiesEntry = entry },
            onDelete = { deleteEntry = entry },
            onDismiss = { menuEntry = null },
        )
    }

    if (showNewFolder) {
        NameDialog(
            title = stringResource(R.string.new_folder),
            initial = "",
            confirmLabel = stringResource(R.string.create),
            onDismiss = { showNewFolder = false },
            onConfirm = { createFolder(it) },
        )
    }

    renameEntry?.let { entry ->
        NameDialog(
            title = stringResource(R.string.rename),
            initial = entry.name,
            confirmLabel = stringResource(R.string.ok),
            onDismiss = { renameEntry = null },
            onConfirm = { renameRemote(entry, it) },
        )
    }

    deleteEntry?.let { entry ->
        DeleteConfirmDialog(
            count = 1,
            onDismiss = { deleteEntry = null },
            onConfirm = { deleteRemote(entry) },
        )
    }

    propertiesEntry?.let { entry ->
        RemotePropertiesDialog(profile, entry) { propertiesEntry = null }
    }

    markerEntry?.let { entry ->
        val key = state.remoteMarkerKey(profile.id, entry.path)
        MarkerDialog(
            title = entry.name,
            initial = state.markerFor(key),
            onSave = { state.setMarker(key, it) },
            onDismiss = { markerEntry = null },
        )
    }

    hashEntry?.let { entry ->
        HashDialog(
            name = entry.name,
            totalBytes = entry.size,
            openStream = {
                val system = fs ?: throw IllegalStateException("Not connected")
                system.openStream(entry.path)
            },
            onDismiss = { hashEntry = null },
        )
    }

    if (showDeleteSelected) {
        DeleteConfirmDialog(
            count = selectedEntries.size,
            onDismiss = { showDeleteSelected = false },
            onConfirm = {
                deleteSelected(selectedEntries)
                selected = emptySet()
            },
        )
    }

    if (showSelectionMore) {
        val single = selectedEntries.singleOrNull()
        AlertDialog(
            onDismissRequest = { showSelectionMore = false },
            title = { Text(stringResource(R.string.more)) },
            text = {
                Column {
                    RemoteActionRow(Icons.Filled.SelectAll, stringResource(R.string.select_all)) {
                        selected = entries.map { it.path }.toSet()
                        showSelectionMore = false
                    }
                    RemoteActionRow(Icons.Filled.SelectAll, stringResource(R.string.invert_selection)) {
                        selected = entries.map { it.path }.toSet() - selected
                        showSelectionMore = false
                    }
                    RemoteActionRow(
                        Icons.Filled.Edit,
                        stringResource(R.string.rename),
                        enabled = single != null,
                    ) {
                        if (single != null) {
                            renameEntry = single
                            selected = emptySet()
                        }
                        showSelectionMore = false
                    }
                    RemoteActionRow(
                        Icons.Filled.Download,
                        stringResource(R.string.network_download),
                        enabled = single != null && !single.isDirectory,
                    ) {
                        if (single != null) downloadToDevice(single)
                        showSelectionMore = false
                    }
                    RemoteActionRow(
                        Icons.Filled.Info,
                        stringResource(R.string.properties),
                        enabled = single != null,
                    ) {
                        if (single != null) propertiesEntry = single
                        showSelectionMore = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSelectionMore = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showRemoteSort) {
        SortSheet(
            spec = remoteSort,
            onApply = { field, order -> remoteSort = SortSpec(field, order) },
            onDismiss = { showRemoteSort = false },
        )
    }

    task?.let { current ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(current.title) },
            text = {
                Column {
                    val fraction = current.fraction
                    if (current.cancellable && current.total > 0) {
                        Text(
                            "${current.percent}%",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (current.total > 0) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                "${Format.size(current.done)} / ${Format.size(current.total)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${current.percent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (current.speedBytesPerSecond > 0) {
                            Spacer(Modifier.height(4.dp))
                            val speed = Format.size(current.speedBytesPerSecond) + "/s"
                            val eta = if (current.etaSeconds > 0) {
                                " · " + stringResource(R.string.download_eta, current.etaSeconds)
                            } else ""
                            Text(
                                speed + eta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (current.detail.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            current.detail,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            confirmButton = {
                if (current.cancellable) {
                    TextButton(onClick = {
                        cancelRequested = true
                        task = task?.copy(detail = context.getString(R.string.operation_cancelling))
                    }) {
                        Text(stringResource(R.string.cancel_operation))
                    }
                }
            },
        )
    }
}

@Composable
private fun RemoteEntryActionsDialog(
    entry: RemoteEntry,
    onOpen: () -> Unit,
    onStream: () -> Unit,
    onCopyStream: () -> Unit,
    onHash: () -> Unit,
    onMarker: () -> Unit,
    onDownload: () -> Unit,
    onRename: () -> Unit,
    onProperties: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val media = entry.toFileItem()
    val isMedia = !entry.isDirectory && (media.isAudio || media.isVideo)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                RemoteActionRow(Icons.Filled.Folder, stringResource(R.string.open)) {
                    onDismiss()
                    onOpen()
                }
                RemoteActionRow(Icons.Filled.PlayCircle, stringResource(R.string.stream_play_other), enabled = isMedia) {
                    onDismiss()
                    onStream()
                }
                RemoteActionRow(Icons.Filled.ContentCopy, stringResource(R.string.stream_copy_url), enabled = isMedia) {
                    onDismiss()
                    onCopyStream()
                }
                RemoteActionRow(Icons.Filled.Download, stringResource(R.string.network_download), enabled = !entry.isDirectory) {
                    onDismiss()
                    onDownload()
                }
                RemoteActionRow(Icons.Filled.Fingerprint, stringResource(R.string.file_hash), enabled = !entry.isDirectory) {
                    onDismiss()
                    onHash()
                }
                RemoteActionRow(Icons.Filled.Tag, stringResource(R.string.marker_title)) {
                    onDismiss()
                    onMarker()
                }
                RemoteActionRow(Icons.Filled.Edit, stringResource(R.string.rename)) {
                    onDismiss()
                    onRename()
                }
                RemoteActionRow(Icons.Filled.Info, stringResource(R.string.properties)) {
                    onDismiss()
                    onProperties()
                }
                RemoteActionRow(
                    Icons.Filled.Delete,
                    stringResource(R.string.delete),
                    destructive = true,
                ) {
                    onDismiss()
                    onDelete()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun RemoteActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                destructive -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
internal fun RemoteBreadcrumb(
    path: String,
    rootLabel: String,
    onNavigate: (String) -> Unit,
    interactive: Boolean = true,
) {
    val parts = remember(path, rootLabel) {
        val list = mutableListOf(rootLabel to "/")
        var current = ""
        path.trim('/').split('/').filter { it.isNotEmpty() }.forEach { part ->
            current = "$current/$part"
            list.add(part to current)
        }
        list
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(parts, key = { it.second }) { (label, target) ->
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (target == path) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .then(
                        if (interactive) Modifier.clickable { onNavigate(target) } else Modifier
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                maxLines = 1,
            )
            if (target != path) {
                Text(
                    "/",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
        }
    }
}

@Composable
private fun RemotePropertiesDialog(
    profile: RemoteProfile,
    entry: RemoteEntry,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(stringResource(R.string.network_storage), profile.name)
                InfoRow(stringResource(R.string.network_protocol), profile.protocol.name)
                InfoRow(stringResource(R.string.network_host), "${profile.host}:${profile.port}")
                if (profile.protocol == RemoteProtocol.SMB) {
                    InfoRow(stringResource(R.string.network_share), profile.share)
                }
                InfoRow(stringResource(R.string.network_remote_path), entry.path)
                InfoRow(
                    stringResource(R.string.file_size),
                    if (entry.isDirectory) stringResource(R.string.folder)
                    else Format.size(entry.size),
                )
                InfoRow(stringResource(R.string.file_modified), Format.date(entry.lastModified))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

private fun uniqueRemoteName(fs: RemoteFileSystem, dir: String, name: String): String {
    val first = RemoteFileSystems.join(dir, name)
    if (!fs.exists(first)) return name
    val dot = name.lastIndexOf('.')
    val base = if (dot > 0) name.substring(0, dot) else name
    val ext = if (dot > 0) name.substring(dot) else ""
    var index = 1
    while (true) {
        val candidate = "$base ($index)$ext"
        if (!fs.exists(RemoteFileSystems.join(dir, candidate))) return candidate
        index++
    }
}

private fun sortRemoteEntries(entries: List<RemoteEntry>, spec: SortSpec): List<RemoteEntry> {
    val comparator = Comparator<RemoteEntry> { a, b ->
        if (a.isDirectory != b.isDirectory) {
            return@Comparator if (a.isDirectory) -1 else 1
        }
        val cmp = when (spec.field) {
            SortField.NAME -> Format.naturalCompare(a.name, b.name)
            SortField.SIZE -> a.size.compareTo(b.size)
            SortField.DATE -> a.lastModified.compareTo(b.lastModified)
            SortField.TYPE -> {
                val typeCmp = a.name.substringAfterLast('.', "").lowercase()
                    .compareTo(b.name.substringAfterLast('.', "").lowercase())
                if (typeCmp != 0) typeCmp else Format.naturalCompare(a.name, b.name)
            }
        }
        if (spec.order == SortOrder.DESC) -cmp else cmp
    }
    return entries.sortedWith(comparator)
}
