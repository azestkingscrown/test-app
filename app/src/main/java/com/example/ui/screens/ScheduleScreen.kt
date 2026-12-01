package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.LocationOn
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceCalendarEvent
import com.example.data.model.ScheduleEntity
import com.example.data.model.ServerConfig
import com.example.ui.components.MinimalEmptyState
import com.example.ui.components.ServerSetupBanner
import com.example.ui.components.SyncBadgeIcon
import com.example.ui.theme.ScheduleTagColors
import com.example.ui.viewmodel.CircleViewModel
import com.example.util.CalendarDayCell
import com.example.util.DateUtils
import com.example.util.YearMonthKey

private val WEEKDAY_LABELS = listOf("일", "월", "화", "수", "목", "금", "토")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    schedules: List<ScheduleEntity>,
    displayedMonth: YearMonthKey,
    selectedDateKey: String,
    deviceCalendarEvents: List<DeviceCalendarEvent>,
    serverConfig: ServerConfig,
    viewModel: CircleViewModel,
    onOpenSettings: () -> Unit,
    onNavigateToChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAllUpcoming by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var pendingExportSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    val calendarImportPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val readGranted = grants[Manifest.permission.READ_CALENDAR] == true
        if (readGranted) {
            viewModel.loadDeviceCalendarEvents()
            showImportSheet = true
        } else {
            viewModel.emitMessage("기기 캘린더를 불러오려면 캘린더 권한을 허용해주세요.")
        }
    }

    val calendarExportPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val writeGranted = grants[Manifest.permission.WRITE_CALENDAR] == true
        val target = pendingExportSchedule
        pendingExportSchedule = null
        if (writeGranted && target != null) {
            viewModel.exportScheduleToDevice(target)
        } else {
            viewModel.emitMessage("기기 캘린더에 등록하려면 캘린더 쓰기 권한이 필요합니다.")
        }
    }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportSchedulesIcs(uri)
        }
    }

    val schedulesByDate = remember(schedules) {
        schedules.groupBy { it.dateKey }
    }

    val visibleSchedules = remember(schedules, selectedDateKey, showAllUpcoming) {
        if (showAllUpcoming) {
            schedules
        } else {
            schedules.filter { it.dateKey == selectedDateKey }
        }
    }

    val monthCells = remember(displayedMonth) {
        DateUtils.buildMonthGrid(displayedMonth)
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!serverConfig.isConfigured) {
                item(key = "server_banner") {
                    ServerSetupBanner(onOpenSettings = onOpenSettings)
                }
            }

            item(key = "calendar_card") {
                MonthlyCalendarCard(
                    displayedMonth = displayedMonth,
                    selectedDateKey = selectedDateKey,
                    cells = monthCells,
                    schedulesByDate = schedulesByDate,
                    onPrevMonth = viewModel::prevMonth,
                    onNextMonth = viewModel::nextMonth,
                    onJumpToToday = viewModel::jumpToToday,
                    onSelectDate = {
                        viewModel.selectDate(it)
                        showAllUpcoming = false
                    },
                )
            }

            item(key = "schedule_controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !showAllUpcoming,
                            onClick = { showAllUpcoming = false },
                            label = { Text(stringResource(R.string.schedule_selected_day)) },
                            modifier = Modifier.testTag("filter_selected_day"),
                        )
                        FilterChip(
                            selected = showAllUpcoming,
                            onClick = { showAllUpcoming = true },
                            label = { Text("${stringResource(R.string.schedule_all_upcoming)} (${schedules.size})") },
                            modifier = Modifier.testTag("filter_all_schedules"),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                if (viewModel.hasCalendarPermission()) {
                                    viewModel.loadDeviceCalendarEvents()
                                    showImportSheet = true
                                } else {
                                    calendarImportPermLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.READ_CALENDAR,
                                            Manifest.permission.WRITE_CALENDAR,
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("import_device_calendar_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.schedule_import_device),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = {
                                exportIcsLauncher.launch("urimoim_schedules.ics")
                            },
                            modifier = Modifier.testTag("export_ics_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = stringResource(R.string.schedule_export_ics),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "date_heading") {
                Text(
                    text = if (showAllUpcoming) {
                        "전체 공유 일정"
                    } else {
                        DateUtils.formatKoreanFullDate(selectedDateKey)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            if (visibleSchedules.isEmpty()) {
                item(key = "empty_schedules") {
                    MinimalEmptyState(
                        icon = Icons.Default.CalendarMonth,
                        title = stringResource(R.string.schedule_empty_title),
                        description = stringResource(R.string.schedule_empty_desc),
                        primaryActionLabel = stringResource(R.string.schedule_add),
                        onPrimaryAction = { showAddSheet = true },
                        secondaryActionLabel = stringResource(R.string.schedule_import_device),
                        onSecondaryAction = {
                            if (viewModel.hasCalendarPermission()) {
                                viewModel.loadDeviceCalendarEvents()
                                showImportSheet = true
                            } else {
                                calendarImportPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR,
                                    ),
                                )
                            }
                        },
                        showIllustration = schedules.isEmpty(),
                    )
                }
            } else {
                items(visibleSchedules, key = { it.id }) { schedule ->
                    ScheduleItemCard(
                        schedule = schedule,
                        showDateBadge = showAllUpcoming,
                        onSaveToDeviceCalendar = {
                            if (viewModel.hasCalendarPermission()) {
                                viewModel.exportScheduleToDevice(schedule)
                            } else {
                                pendingExportSchedule = schedule
                                calendarExportPermLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR,
                                    ),
                                )
                            }
                        },
                        onShareToChat = {
                            viewModel.shareScheduleToChat(schedule)
                            onNavigateToChat()
                        },
                        onDelete = { viewModel.deleteSchedule(schedule.id) },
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
                .testTag("add_schedule_fab"),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.schedule_add),
            )
        }
    }

    if (showAddSheet) {
        AddScheduleBottomSheet(
            initialDateKey = selectedDateKey,
            hasCalendarPermission = viewModel.hasCalendarPermission(),
            onDismiss = { showAddSheet = false },
            onSave = { title, dateKey, start, end, location, memo, colorIdx, alsoDevice ->
                viewModel.addSchedule(
                    title = title,
                    dateKey = dateKey,
                    startTime = start,
                    endTime = end,
                    location = location,
                    memo = memo,
                    colorIndex = colorIdx,
                    alsoSaveToDeviceCalendar = alsoDevice,
                )
                viewModel.selectDate(dateKey)
                showAddSheet = false
            },
        )
    }

    if (showImportSheet) {
        ImportDeviceCalendarSheet(
            events = deviceCalendarEvents,
            onDismiss = { showImportSheet = false },
            onImport = { picked ->
                viewModel.importDeviceCalendarEvents(picked)
                showImportSheet = false
            },
        )
    }
}

@Composable
private fun MonthlyCalendarCard(
    displayedMonth: YearMonthKey,
    selectedDateKey: String,
    cells: List<CalendarDayCell>,
    schedulesByDate: Map<String, List<ScheduleEntity>>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToToday: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrevMonth,
                        modifier = Modifier.testTag("prev_month_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "이전 달",
                        )
                    }
                    Text(
                        text = displayedMonth.formattedKorean(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(
                        onClick = onNextMonth,
                        modifier = Modifier.testTag("next_month_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "다음 달",
                        )
                    }
                }

                TextButton(
                    onClick = onJumpToToday,
                    modifier = Modifier.testTag("jump_today_button"),
                ) {
                    Text(
                        text = "오늘",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                WEEKDAY_LABELS.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall,
                        color = when (index) {
                            0 -> MaterialTheme.colorScheme.secondary
                            6 -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            cells.chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { cell ->
                        val isSelected = cell.dateKey == selectedDateKey
                        val dayEvents = schedulesByDate[cell.dateKey].orEmpty()

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.05f)
                                .padding(2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        isSelected -> MaterialTheme.colorScheme.primary
                                        cell.isToday -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> Color.Transparent
                                    },
                                )
                                .clickable { onSelectDate(cell.dateKey) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = cell.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected || cell.isToday) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        !cell.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        cell.isToday -> MaterialTheme.colorScheme.onSecondaryContainer
                                        cell.isSunday -> MaterialTheme.colorScheme.secondary
                                        cell.isSaturday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (dayEvents.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        dayEvents.take(3).forEach { ev ->
                                            val dotColor = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                ScheduleTagColors[ev.colorIndex.coerceIn(0, ScheduleTagColors.lastIndex)]
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(4.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleItemCard(
    schedule: ScheduleEntity,
    showDateBadge: Boolean,
    onSaveToDeviceCalendar: () -> Unit,
    onShareToChat: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = ScheduleTagColors[schedule.colorIndex.coerceIn(0, ScheduleTagColors.lastIndex)]

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_item_${schedule.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (showDateBadge) {
                            Text(
                                text = DateUtils.formatKoreanShortDate(schedule.dateKey),
                                style = MaterialTheme.typography.labelMedium,
                                color = accent,
                            )
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${schedule.startTime} - ${schedule.endTime}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        SyncBadgeIcon(syncStatus = schedule.syncStatus)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = schedule.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (schedule.location.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = schedule.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (schedule.memo.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = schedule.memo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "작성: ${schedule.authorName.ifBlank { "나" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onSaveToDeviceCalendar) {
                        Icon(
                            imageVector = Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "기기 저장", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(onClick = onShareToChat) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "채팅 공유", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.schedule_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddScheduleBottomSheet(
    initialDateKey: String,
    hasCalendarPermission: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Int, Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var dateKey by remember { mutableStateOf(initialDateKey) }
    var startTime by remember { mutableStateOf("19:00") }
    var endTime by remember { mutableStateOf("21:00") }
    var location by remember { mutableStateOf("") }
    var memo by remember { mutableStateOf("") }
    var colorIndex by remember { mutableIntStateOf(0) }
    var alsoDeviceCalendar by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        alsoDeviceCalendar = grants[Manifest.permission.WRITE_CALENDAR] == true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "새 공유 일정",
                style = MaterialTheme.typography.headlineSmall,
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("일정 제목 *") },
                placeholder = { Text("예: 동창회 저녁 모임") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_title_input"),
            )

            OutlinedTextField(
                value = dateKey,
                onValueChange = { dateKey = it },
                label = { Text("날짜 (YYYY-MM-DD)") },
                leadingIcon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_date_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = { Text("시작 시간") },
                    placeholder = { Text("19:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = endTime,
                    onValueChange = { endTime = it },
                    label = { Text("종료 시간") },
                    placeholder = { Text("21:00") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("장소 (선택)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = memo,
                onValueChange = { memo = it },
                label = { Text("메모 (선택)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(text = "태그 색상", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScheduleTagColors.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .clickable { colorIndex = idx },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (colorIndex == idx) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "선택됨",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "내 기기 캘린더에도 등록",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "외부 서버 저장과 동시에 휴대폰 캘린더에 추가합니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = alsoDeviceCalendar,
                        onCheckedChange = { checked ->
                            if (checked && !hasCalendarPermission) {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR,
                                    ),
                                )
                            } else {
                                alsoDeviceCalendar = checked
                            }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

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
                    onClick = {
                        onSave(
                            title,
                            dateKey.ifBlank { initialDateKey },
                            startTime.ifBlank { "10:00" },
                            endTime.ifBlank { "11:00" },
                            location,
                            memo,
                            colorIndex,
                            alsoDeviceCalendar,
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_schedule_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("공유 등록")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportDeviceCalendarSheet(
    events: List<DeviceCalendarEvent>,
    onDismiss: () -> Unit,
    onImport: (List<DeviceCalendarEvent>) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedIds = remember { mutableStateListOf<Long>() }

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
        ) {
            Text(
                text = "기기 캘린더에서 가져오기",
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "최근 및 예정된 기기 일정 중 지인들과 공유할 항목을 선택하세요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (events.isEmpty()) {
                Text(
                    text = "기기 캘린더에 등록된 최근 일정이 없습니다.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(events, key = { it.deviceEventId }) { ev ->
                        val checked = selectedIds.contains(ev.deviceEventId)
                        Surface(
                            onClick = {
                                if (checked) selectedIds.remove(ev.deviceEventId)
                                else selectedIds.add(ev.deviceEventId)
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
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (checked) selectedIds.remove(ev.deviceEventId)
                                        else selectedIds.add(ev.deviceEventId)
                                    },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${DateUtils.formatKoreanShortDate(ev.dateKey)} ${ev.startTime}~${ev.endTime}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val picked = events.filter { selectedIds.contains(it.deviceEventId) }
                    onImport(picked)
                },
                enabled = selectedIds.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("선택한 일정 ${selectedIds.size}건 공유하기")
            }
        }
    }
}
