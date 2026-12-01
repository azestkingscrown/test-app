package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PersonAddAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceContactItem
import com.example.data.model.ServerConfig
import com.example.data.model.SharedContactEntity
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.ServerSetupBanner
import com.example.ui.components.SyncBadgeIcon
import com.example.ui.viewmodel.CircleViewModel

private val DEFAULT_CONTACT_TAGS = listOf("전체", "지인", "가족", "대학", "직장", "동호회")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    contacts: List<SharedContactEntity>,
    deviceContacts: List<DeviceContactItem>,
    serverConfig: ServerConfig,
    viewModel: CircleViewModel,
    onOpenSettings: () -> Unit,
    onNavigateToChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("전체") }
    var showAddSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<SharedContactEntity?>(null) }
    var pendingDeviceSaveContact by remember { mutableStateOf<SharedContactEntity?>(null) }
    var pendingVcfContact by remember { mutableStateOf<SharedContactEntity?>(null) }

    val importPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val readGranted = grants[Manifest.permission.READ_CONTACTS] == true
        if (readGranted) {
            viewModel.loadDeviceContacts()
            showImportSheet = true
        } else {
            viewModel.emitMessage("기기 연락처를 불러오려면 연락처 권한을 허용해주세요.")
        }
    }

    val saveToDevicePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val writeGranted = grants[Manifest.permission.WRITE_CONTACTS] == true
        val target = pendingDeviceSaveContact
        pendingDeviceSaveContact = null
        if (writeGranted && target != null) {
            viewModel.exportContactToDevice(target)
        } else {
            viewModel.emitMessage("기기 연락처에 저장하려면 연락처 쓰기 권한이 필요합니다.")
        }
    }

    val exportVcfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/vcard"),
    ) { uri ->
        val target = pendingVcfContact
        pendingVcfContact = null
        if (uri != null && target != null) {
            viewModel.exportContactVcf(target, uri)
        }
    }

    val filteredContacts = remember(contacts, searchQuery, selectedTag) {
        val q = searchQuery.trim().lowercase()
        contacts.filter { c ->
            val tagMatch = selectedTag == "전체" || c.groupTag == selectedTag
            val queryMatch = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.phoneNumber.lowercase().contains(q) ||
                c.groupTag.lowercase().contains(q) ||
                c.memo.lowercase().contains(q)
            tagMatch && queryMatch
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!serverConfig.isConfigured) {
                item(key = "contacts_server_banner") {
                    ServerSetupBanner(onOpenSettings = onOpenSettings)
                }
            }

            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.contacts_search_hint)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "검색어 지우기")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contacts_search_input"),
                )
            }

            item(key = "tag_chips_and_import") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(DEFAULT_CONTACT_TAGS) { tag ->
                            FilterChip(
                                selected = selectedTag == tag,
                                onClick = { selectedTag = tag },
                                label = { Text(tag) },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            if (viewModel.hasContactsPermission()) {
                                viewModel.loadDeviceContacts()
                                showImportSheet = true
                            } else {
                                importPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.WRITE_CONTACTS,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.testTag("import_device_contacts_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("기기 불러오기")
                    }
                }
            }

            if (filteredContacts.isEmpty()) {
                item(key = "empty_contacts") {
                    MinimalEmptyState(
                        icon = Icons.Default.Contacts,
                        title = stringResource(R.string.contacts_empty_title),
                        description = stringResource(R.string.contacts_empty_desc),
                        primaryActionLabel = stringResource(R.string.contacts_add),
                        onPrimaryAction = { showAddSheet = true },
                        secondaryActionLabel = stringResource(R.string.contacts_import_device),
                        onSecondaryAction = {
                            if (viewModel.hasContactsPermission()) {
                                viewModel.loadDeviceContacts()
                                showImportSheet = true
                            } else {
                                importPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CONTACTS,
                                        Manifest.permission.WRITE_CONTACTS,
                                    ),
                                )
                            }
                        },
                    )
                }
            } else {
                items(filteredContacts, key = { it.id }) { contact ->
                    ContactRowCard(
                        contact = contact,
                        onClick = { selectedContact = contact },
                        onDial = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                            runCatching { context.startActivity(intent) }
                        },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_contact_fab"),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.contacts_add),
            )
        }
    }

    if (showAddSheet) {
        AddContactBottomSheet(
            onDismiss = { showAddSheet = false },
            onSave = { name, phone, tag, memo ->
                viewModel.addContact(name, phone, tag, memo)
                showAddSheet = false
            },
        )
    }

    if (showImportSheet) {
        ImportDeviceContactsSheet(
            deviceContacts = deviceContacts,
            onDismiss = { showImportSheet = false },
            onImport = { picked, tag ->
                viewModel.importDeviceContacts(picked, tag)
                showImportSheet = false
            },
        )
    }

    selectedContact?.let { contact ->
        ContactDetailSheet(
            contact = contact,
            onDismiss = { selectedContact = null },
            onDial = {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                runCatching { context.startActivity(intent) }
            },
            onSaveToDevice = {
                if (viewModel.hasContactsPermission()) {
                    viewModel.exportContactToDevice(contact)
                } else {
                    pendingDeviceSaveContact = contact
                    saveToDevicePermLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS,
                            Manifest.permission.WRITE_CONTACTS,
                        ),
                    )
                }
                selectedContact = null
            },
            onExportVcf = {
                pendingVcfContact = contact
                exportVcfLauncher.launch("${contact.name}.vcf")
                selectedContact = null
            },
            onShareToChat = {
                viewModel.shareContactToChat(contact)
                selectedContact = null
                onNavigateToChat()
            },
            onDelete = {
                viewModel.deleteContact(contact.id)
                selectedContact = null
            },
        )
    }
}

@Composable
private fun ContactRowCard(
    contact: SharedContactEntity,
    onClick: () -> Unit,
    onDial: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("contact_item_${contact.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialsAvatar(name = contact.name, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = contact.groupTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    SyncBadgeIcon(syncStatus = contact.syncStatus)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = contact.phoneNumber,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (contact.memo.isNotBlank()) {
                    Text(
                        text = contact.memo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onDial) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = stringResource(R.string.contacts_call),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactDetailSheet(
    contact: SharedContactEntity,
    onDismiss: () -> Unit,
    onDial: () -> Unit,
    onSaveToDevice: () -> Unit,
    onExportVcf: () -> Unit,
    onShareToChat: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InitialsAvatar(name = contact.name, size = 54.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = contact.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = contact.phoneNumber,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "${contact.groupTag} · 공유: ${contact.sharedBy.ifBlank { "나" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (contact.memo.isNotBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = contact.memo,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDial,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("전화 걸기")
                }
                OutlinedButton(
                    onClick = onShareToChat,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("채팅 공유")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onSaveToDevice,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.PersonAddAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("기기 저장")
                }
                OutlinedButton(
                    onClick = onExportVcf,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("VCF 저장")
                }
            }

            TextButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.End),
            ) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("공유 목록에서 삭제", color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddContactBottomSheet(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var selectedTag by remember { mutableStateOf("지인") }
    var memo by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = "공유 연락처 추가", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("이름 *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contact_name_input"),
            )

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("전화번호 *") },
                placeholder = { Text("010-1234-5678") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("contact_phone_input"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DEFAULT_CONTACT_TAGS.drop(1)) { tag ->
                    FilterChip(
                        selected = selectedTag == tag,
                        onClick = { selectedTag = tag },
                        label = { Text(tag) },
                    )
                }
            }

            OutlinedTextField(
                value = memo,
                onValueChange = { memo = it },
                label = { Text("메모 (선택)") },
                placeholder = { Text("소속, 관계 등 간단한 메모") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("취소")
                }
                Button(
                    onClick = { onSave(name, phone, selectedTag, memo) },
                    enabled = name.isNotBlank() && phone.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_contact_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("공유 저장")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportDeviceContactsSheet(
    deviceContacts: List<DeviceContactItem>,
    onDismiss: () -> Unit,
    onImport: (List<DeviceContactItem>, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedKeys = remember { mutableStateListOf<String>() }
    var search by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("지인") }

    val filtered = remember(deviceContacts, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) deviceContacts
        else deviceContacts.filter {
            it.name.lowercase().contains(q) || it.phoneNumber.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "기기 연락처에서 불러오기", style = MaterialTheme.typography.headlineSmall)

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("이름 또는 번호 검색") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DEFAULT_CONTACT_TAGS.drop(1)) { t ->
                    FilterChip(
                        selected = tag == t,
                        onClick = { tag = t },
                        label = { Text("태그: $t") },
                    )
                }
            }

            if (filtered.isEmpty()) {
                Text(
                    text = "표시할 기기 연락처가 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(filtered, key = { "${it.deviceContactId}_${it.phoneNumber}" }) { item ->
                        val key = "${item.deviceContactId}_${item.phoneNumber}"
                        val checked = selectedKeys.contains(key)
                        Surface(
                            onClick = {
                                if (checked) selectedKeys.remove(key) else selectedKeys.add(key)
                            },
                            shape = MaterialTheme.shapes.medium,
                            color = if (checked) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selectedKeys.remove(key) else selectedKeys.add(key)
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = item.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = item.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val picked = deviceContacts.filter {
                        selectedKeys.contains("${it.deviceContactId}_${it.phoneNumber}")
                    }
                    onImport(picked, tag)
                },
                enabled = selectedKeys.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("선택한 연락처 ${selectedKeys.size}건 공유하기")
            }
        }
    }
}
