package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ServerConfig
import com.example.ui.theme.StatusConnected
import com.example.ui.theme.StatusPending
import com.example.ui.viewmodel.CircleViewModel
import com.example.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    serverConfig: ServerConfig,
    connectionTestMessage: String?,
    isTestingConnection: Boolean,
    viewModel: CircleViewModel,
    onNavigateBack: () -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    var displayName by remember { mutableStateOf(serverConfig.myDisplayName) }
    var phoneNumber by remember { mutableStateOf(serverConfig.myPhoneNumber) }
    var serverUrl by remember { mutableStateOf(serverConfig.serverBaseUrl) }
    var groupId by remember { mutableStateOf(serverConfig.groupId) }
    var authToken by remember { mutableStateOf(serverConfig.authToken) }
    var showToken by remember { mutableStateOf(false) }
    var showApiSpec by remember { mutableStateOf(false) }

    var contactsGranted by remember { mutableStateOf(viewModel.hasContactsPermission()) }
    var calendarGranted by remember { mutableStateOf(viewModel.hasCalendarPermission()) }

    LaunchedEffect(serverConfig) {
        displayName = serverConfig.myDisplayName
        phoneNumber = serverConfig.myPhoneNumber
        serverUrl = serverConfig.serverBaseUrl
        groupId = serverConfig.groupId
        authToken = serverConfig.authToken
    }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        contactsGranted = viewModel.hasContactsPermission()
    }

    val calendarPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        calendarGranted = viewModel.hasCalendarPermission()
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "profile_card") {
                    SettingsSectionCard(title = stringResource(R.string.settings_profile_section)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("내 이름 (채팅 및 작성자 표시)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_name_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("내 전화번호 (선택)") },
                            placeholder = { Text("010-0000-0000") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item(key = "server_card") {
                    SettingsSectionCard(title = stringResource(R.string.settings_server_section)) {
                        Text(
                            text = "지인들과 함께 사용하는 외부 서버 주소를 입력하면 일정·연락처·채팅이 해당 서버에 보관 및 동기화됩니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("외부 서버 주소 (Base URL)") },
                            placeholder = { Text("https://server.example.com/api/") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_server_url_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = groupId,
                            onValueChange = { groupId = it },
                            label = { Text("모임 방 코드 (Group ID)") },
                            placeholder = { Text("my-circle") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_group_id_input"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = authToken,
                            onValueChange = { authToken = it },
                            label = { Text("서버 인증 키 / 토큰 (선택)") },
                            singleLine = true,
                            visualTransformation = if (showToken) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(onClick = { showToken = !showToken }) {
                                    Icon(
                                        imageVector = if (showToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "토큰 표시 전환",
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_auth_token_input"),
                        )

                        if (serverConfig.lastSyncedAt > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "마지막 동기화: ${DateUtils.formatSyncTime(serverConfig.lastSyncedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        connectionTestMessage?.let { msg ->
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.testServerConnection(serverUrl, groupId, authToken)
                                },
                                enabled = !isTestingConnection && serverUrl.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_connection_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                if (isTestingConnection) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(stringResource(R.string.settings_test_connection))
                                }
                            }
                            Button(
                                onClick = {
                                    viewModel.saveServerSettings(
                                        serverBaseUrl = serverUrl,
                                        groupId = groupId,
                                        authToken = authToken,
                                        myDisplayName = displayName,
                                        myPhoneNumber = phoneNumber,
                                        syncAfterSave = true,
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_server_settings_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(stringResource(R.string.settings_save_and_sync))
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { showApiSpec = !showApiSpec },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_api_spec_title),
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = if (showApiSpec) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                            )
                        }

                        AnimatedVisibility(visible = showApiSpec) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = """
                                        GET  /health
                                        GET  /groups/{groupId}/schedules
                                        POST /groups/{groupId}/schedules
                                        DELETE /groups/{groupId}/schedules/{id}
                                        GET  /groups/{groupId}/contacts
                                        POST /groups/{groupId}/contacts
                                        DELETE /groups/{groupId}/contacts/{id}
                                        GET  /groups/{groupId}/messages
                                        POST /groups/{groupId}/messages
                                        POST /groups/{groupId}/attachments (multipart)
                                        Header: Authorization: Bearer <token>
                                        Header: X-Group-Id: <groupId>
                                    """.trimIndent(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }

                item(key = "permissions_card") {
                    SettingsSectionCard(title = stringResource(R.string.settings_permissions_section)) {
                        Text(
                            text = "이 앱은 요청하신 연락처·캘린더·저장소 외의 불필요한 권한(위치, 카메라, 마이크 등)을 요구하지 않습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        PermissionRow(
                            icon = Icons.Default.Contacts,
                            title = stringResource(R.string.perm_contacts_title),
                            description = stringResource(R.string.perm_contacts_desc),
                            statusLabel = if (contactsGranted) stringResource(R.string.perm_granted) else stringResource(R.string.perm_required),
                            isGranted = contactsGranted,
                            actionLabel = if (contactsGranted) null else stringResource(R.string.perm_request),
                            onAction = {
                                contactsPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.WRITE_CONTACTS,
                                    ),
                                )
                            },
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )

                        PermissionRow(
                            icon = Icons.Default.CalendarMonth,
                            title = stringResource(R.string.perm_calendar_title),
                            description = stringResource(R.string.perm_calendar_desc),
                            statusLabel = if (calendarGranted) stringResource(R.string.perm_granted) else stringResource(R.string.perm_required),
                            isGranted = calendarGranted,
                            actionLabel = if (calendarGranted) null else stringResource(R.string.perm_request),
                            onAction = {
                                calendarPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR,
                                    ),
                                )
                            },
                        )

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )

                        PermissionRow(
                            icon = Icons.Default.FolderOpen,
                            title = stringResource(R.string.perm_storage_title),
                            description = stringResource(R.string.perm_storage_desc),
                            statusLabel = stringResource(R.string.perm_ready),
                            isGranted = true,
                            actionLabel = null,
                            onAction = {},
                        )
                    }
                }

                item(key = "storage_backup_card") {
                    SettingsSectionCard(title = stringResource(R.string.settings_storage_backup_section)) {
                        Text(
                            text = "저장소에 모임 데이터를 JSON으로 백업하거나 다른 기기에서 복원할 수 있습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { exportBackupLauncher.launch("urimoim_backup.json") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_backup_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("백업 저장")
                            }
                            OutlinedButton(
                                onClick = { importBackupLauncher.launch(arrayOf("application/json")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("import_backup_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("백업 복원")
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    statusLabel: String,
    isGranted: Boolean,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isGranted) StatusConnected.copy(alpha = 0.14f) else StatusPending.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isGranted) StatusConnected else StatusPending,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (actionLabel != null) {
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(onClick = onAction) {
                Text(text = actionLabel)
            }
        }
    }
}
