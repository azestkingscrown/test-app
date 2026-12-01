package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ChatMessageEntity
import com.example.data.model.MessageType
import com.example.data.model.ScheduleEntity
import com.example.data.model.ServerConfig
import com.example.data.model.SharedContactEntity
import com.example.ui.components.InitialsAvatar
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.ServerSetupBanner
import com.example.ui.components.SyncBadgeIcon
import com.example.ui.viewmodel.CircleViewModel
import com.example.util.DateUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessageEntity>,
    schedules: List<ScheduleEntity>,
    contacts: List<SharedContactEntity>,
    serverConfig: ServerConfig,
    viewModel: CircleViewModel,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by remember { mutableStateOf("") }
    var showAttachTray by remember { mutableStateOf(false) }
    var showSchedulePicker by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }
    var pendingSaveLocalPath by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.sendPhotoAttachment(uri)
            showAttachTray = false
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.sendFileAttachment(uri)
            showAttachTray = false
        }
    }

    val saveAttachmentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { uri ->
        val srcPath = pendingSaveLocalPath
        pendingSaveLocalPath = null
        if (uri != null && !srcPath.isNullOrBlank()) {
            viewModel.saveAttachmentToStorage(srcPath, uri)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
                .imePadding(),
        ) {
            if (!serverConfig.isConfigured) {
                ServerSetupBanner(
                    onOpenSettings = onOpenSettings,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MinimalEmptyState(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        title = stringResource(R.string.chat_empty_title),
                        description = stringResource(R.string.chat_empty_desc),
                        primaryActionLabel = "사진 공유하기",
                        onPrimaryAction = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        secondaryActionLabel = "서버 설정",
                        onSecondaryAction = onOpenSettings,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubbleRow(
                            message = msg,
                            onSaveAttachment = { localPath, fileName ->
                                pendingSaveLocalPath = localPath
                                saveAttachmentLauncher.launch(fileName)
                            },
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showAttachTray) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        AttachOptionItem(
                            icon = Icons.Outlined.PhotoLibrary,
                            label = stringResource(R.string.chat_attach_photo),
                            tag = "chat_attach_photo_btn",
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        AttachOptionItem(
                            icon = Icons.Outlined.AttachFile,
                            label = stringResource(R.string.chat_attach_file),
                            tag = "chat_attach_file_btn",
                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        )
                        AttachOptionItem(
                            icon = Icons.Outlined.CalendarMonth,
                            label = stringResource(R.string.chat_attach_schedule),
                            tag = "chat_attach_schedule_btn",
                            onClick = {
                                showAttachTray = false
                                showSchedulePicker = true
                            },
                        )
                        AttachOptionItem(
                            icon = Icons.Outlined.Contacts,
                            label = stringResource(R.string.chat_attach_contact),
                            tag = "chat_attach_contact_btn",
                            onClick = {
                                showAttachTray = false
                                showContactPicker = true
                            },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = { showAttachTray = !showAttachTray },
                        modifier = Modifier.testTag("chat_attach_toggle_button"),
                    ) {
                        Icon(
                            imageVector = if (showAttachTray) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "공유 메뉴",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                    )

                    Surface(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                viewModel.sendTextMessage(inputText)
                                inputText = ""
                            }
                        },
                        enabled = inputText.isNotBlank(),
                        shape = CircleShape,
                        color = if (inputText.isNotBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_send_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.chat_send),
                                tint = if (inputText.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSchedulePicker) {
        SharePickerSheet(
            title = "채팅에 공유할 일정 선택",
            emptyText = "공유된 일정이 없습니다. 일정 탭에서 먼저 등록해보세요.",
            items = schedules.map {
                it.id to ("${it.title}\n${DateUtils.formatKoreanShortDate(it.dateKey)} ${it.startTime}~${it.endTime}")
            },
            onDismiss = { showSchedulePicker = false },
            onPick = { id ->
                schedules.firstOrNull { it.id == id }?.let { viewModel.shareScheduleToChat(it) }
                showSchedulePicker = false
            },
        )
    }

    if (showContactPicker) {
        SharePickerSheet(
            title = "채팅에 공유할 연락처 선택",
            emptyText = "공유된 연락처가 없습니다. 연락처 탭에서 먼저 추가해보세요.",
            items = contacts.map { it.id to ("${it.name} (${it.groupTag})\n${it.phoneNumber}") },
            onDismiss = { showContactPicker = false },
            onPick = { id ->
                contacts.firstOrNull { it.id == id }?.let { viewModel.shareContactToChat(it) }
                showContactPicker = false
            },
        )
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessageEntity,
    onSaveAttachment: (localPath: String, fileName: String) -> Unit,
) {
    val isMine = message.isMine
    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }
    val bubbleColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isMine) {
            InitialsAvatar(name = message.senderName, size = 34.dp)
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            if (!isMine) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                )
            }

            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    when (message.messageType) {
                        MessageType.IMAGE -> {
                            val model: Any? = when {
                                !message.attachmentUri.isNullOrBlank() && File(message.attachmentUri).exists() ->
                                    File(message.attachmentUri)
                                !message.attachmentRemoteUrl.isNullOrBlank() ->
                                    message.attachmentRemoteUrl
                                else -> null
                            }
                            if (model != null) {
                                AsyncImage(
                                    model = model,
                                    contentDescription = message.attachmentName ?: "공유된 사진",
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            Text(
                                text = message.attachmentName ?: message.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = contentColor,
                            )
                            if (!message.attachmentUri.isNullOrBlank() && File(message.attachmentUri).exists()) {
                                TextButton(
                                    onClick = {
                                        onSaveAttachment(
                                            message.attachmentUri,
                                            message.attachmentName ?: "shared_photo.jpg",
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.chat_save_file),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor,
                                    )
                                }
                            }
                        }

                        MessageType.FILE -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = message.attachmentName ?: "첨부파일",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = contentColor,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!message.attachmentUri.isNullOrBlank() && File(message.attachmentUri).exists()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(
                                    onClick = {
                                        onSaveAttachment(
                                            message.attachmentUri,
                                            message.attachmentName ?: "shared_file",
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.chat_save_file),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = contentColor,
                                    )
                                }
                            }
                        }

                        MessageType.SCHEDULE, MessageType.CONTACT -> {
                            val badgeLabel = if (message.messageType == MessageType.SCHEDULE) "공유 일정" else "공유 연락처"
                            val badgeIcon = if (message.messageType == MessageType.SCHEDULE) {
                                Icons.Outlined.CalendarMonth
                            } else {
                                Icons.Outlined.Contacts
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = null,
                                    tint = contentColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = contentColor.copy(alpha = 0.85f),
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor,
                            )
                        }

                        else -> {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                Text(
                    text = DateUtils.formatChatTime(message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isMine) {
                    SyncBadgeIcon(syncStatus = message.syncStatus)
                }
            }
        }
    }
}

@Composable
private fun AttachOptionItem(
    icon: ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharePickerSheet(
    title: String,
    emptyText: String,
    items: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            if (items.isEmpty()) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.first }) { (id, label) ->
                        Surface(
                            onClick = { onPick(id) },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
