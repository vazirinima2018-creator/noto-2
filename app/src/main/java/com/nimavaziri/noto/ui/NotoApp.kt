package com.nimavaziri.noto.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.online.OnlineGateway
import kotlinx.coroutines.launch

enum class TopTab {
    TODAY, TASKS, NOTES, INTERESTS, MORE
}

/* ==================== Checklist Helper Functions ==================== */

data class ChecklistLine(
    val lineIndex: Int,
    val isChecked: Boolean,
    val text: String,
    val isChecklist: Boolean
)

fun parseNoteLines(body: String): List<ChecklistLine> {
    if (body.isBlank()) return emptyList()
    return body.lines().mapIndexed { index, line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("- [x] ", ignoreCase = true) || trimmed.startsWith("[x] ", ignoreCase = true) -> {
                val prefix = if (trimmed.startsWith("- [x] ", ignoreCase = true)) "- [x] " else "[x] "
                ChecklistLine(index, true, trimmed.substring(prefix.length), true)
            }
            trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ") -> {
                val prefix = if (trimmed.startsWith("- [ ] ")) "- [ ] " else "[ ] "
                ChecklistLine(index, false, trimmed.substring(prefix.length), true)
            }
            else -> ChecklistLine(index, false, line, false)
        }
    }
}

fun toggleChecklineInBody(body: String, lineIndex: Int): String {
    val lines = body.lines().toMutableList()
    if (lineIndex in lines.indices) {
        val line = lines[lineIndex]
        val trimmed = line.trimStart()
        val indent = line.substring(0, line.length - trimmed.length)
        val newLine = when {
            trimmed.startsWith("- [ ] ") -> indent + "- [x] " + trimmed.substring(6)
            trimmed.startsWith("- [x] ", ignoreCase = true) -> indent + "- [ ] " + trimmed.substring(6)
            trimmed.startsWith("[ ] ") -> indent + "[x] " + trimmed.substring(4)
            trimmed.startsWith("[x] ", ignoreCase = true) -> indent + "[ ] " + trimmed.substring(4)
            else -> line
        }
        lines[lineIndex] = newLine
    }
    return lines.joinToString("\n")
}

/* ==================== Main NotoApp Container ==================== */

@Composable
fun NotoApp(
    viewModel: NotoViewModel,
    onlineGateway: OnlineGateway,
    modifier: Modifier = Modifier
) {
    var currentTab by remember { mutableStateOf(TopTab.TODAY) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var isNewTaskDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var isNewNoteScreen by remember { mutableStateOf(false) }
    var showSweetThoughts by rememberSaveable { mutableStateOf(false) }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val transactions by viewModel.financeTransactions.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isPersian = prefs.languageTag.startsWith("fa")

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val isNoteEditorOpen = editingNote != null || isNewNoteScreen
    val isTaskDialogOpen = editingTask != null || isNewTaskDialog
    val hasBottomBar = !isNoteEditorOpen && !showSweetThoughts

    // Show status messages from the ViewModel (Sweet Thoughts, podcasts, backup)
    LaunchedEffect(statusMessage) {
        val message = statusMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    // Note editor handles its own back button (it saves the note).
    BackHandler(enabled = isTaskDialogOpen || showSweetThoughts) {
        if (isTaskDialogOpen) {
            editingTask = null
            isNewTaskDialog = false
        } else {
            showSweetThoughts = false
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            isNoteEditorOpen -> NoteEditorScreen(
                initialNote = editingNote,
                onClose = {
                    editingNote = null
                    isNewNoteScreen = false
                },
                onSave = { id, title, body ->
                    viewModel.saveNote(id = id, title = title, body = body, projectId = null)
                    editingNote = null
                    isNewNoteScreen = false
                    scope.launch {
                        snackbarHostState.showSnackbar(if (isPersian) "یادداشت ذخیره شد" else "Note saved")
                    }
                },
                onDelete = { noteId ->
                    viewModel.deleteNote(noteId)
                    editingNote = null
                    isNewNoteScreen = false
                    scope.launch {
                        snackbarHostState.showSnackbar(if (isPersian) "یادداشت حذف شد" else "Note deleted")
                    }
                }
            )

            showSweetThoughts -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                SweetThoughtsScreen(
                    viewModel = viewModel,
                    onlineGateway = onlineGateway,
                    isPersian = isPersian,
                    onBack = { showSweetThoughts = false }
                )
            }

            else -> Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NotoBottomNavigationBar(
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it }
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (currentTab) {
                        TopTab.TODAY -> TodayScreen(
                            viewModel = viewModel,
                            isPersian = isPersian,
                            onOpenNote = { note -> editingNote = note },
                            onNewNote = { isNewNoteScreen = true },
                            onOpenTask = { task -> editingTask = task },
                            onNewTask = { isNewTaskDialog = true }
                        )
                        TopTab.TASKS -> TasksScreen(
                            viewModel = viewModel,
                            isPersian = isPersian,
                            onOpenTask = { task -> editingTask = task },
                            onNewTask = { isNewTaskDialog = true }
                        )
                        TopTab.NOTES -> NotesScreen(
                            viewModel = viewModel,
                            isPersian = isPersian,
                            onOpenNote = { note -> editingNote = note },
                            onNewNote = { isNewNoteScreen = true }
                        )
                        TopTab.INTERESTS -> InterestsHubScreen(
                            prefs = prefs,
                            todayIso = viewModel.todayIso(),
                            isPersian = isPersian,
                            interests = interests,
                            transactions = transactions,
                            onEditProfile = { currentTab = TopTab.MORE },
                            onAddInterest = { category, title, subtitle, status, rating, metricMinutes ->
                                viewModel.addInterest(category, title, subtitle, status, rating, metricMinutes)
                            },
                            onCycleStatus = { item -> viewModel.cycleInterestStatus(item) },
                            onUpdateRating = { item, rating -> viewModel.updateInterestRating(item, rating) },
                            onDeleteInterest = { id -> viewModel.deleteInterest(id) },
                            onAddTransaction = { type, amountToman, category, title ->
                                viewModel.addFinanceTransaction(type, amountToman, category, title)
                            },
                            onDeleteTransaction = { id -> viewModel.deleteFinanceTransaction(id) }
                        )
                        TopTab.MORE -> MoreScreensHost(
                            viewModel = viewModel,
                            onNavigateToSweetThoughts = { showSweetThoughts = true }
                        )
                    }
                }
            }
        }

        if (isTaskDialogOpen) {
            TaskEditorDialog(
                initialTask = editingTask,
                isPersian = isPersian,
                onDismiss = {
                    editingTask = null
                    isNewTaskDialog = false
                },
                onSave = { id, title, dueDate ->
                    viewModel.saveTask(
                        id = id,
                        title = title,
                        dueDateIso = dueDate,
                        reminderLocalHour = null,
                        reminderLocalMinute = null,
                        requestExactAlarm = false,
                        recurrenceRule = RecurrenceRule.NONE,
                        projectId = null,
                        relatedNoteId = null
                    )
                    editingTask = null
                    isNewTaskDialog = false
                },
                onDelete = { taskId ->
                    viewModel.deleteTask(taskId)
                    editingTask = null
                    isNewTaskDialog = false
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (hasBottomBar) 88.dp else 16.dp
                )
        )
    }
}

/* ==================== Minimal Material 3 Bottom Navigation ==================== */

@Composable
private fun NotoBottomNavigationBar(
    currentTab: TopTab,
    onSelectTab: (TopTab) -> Unit
) {
    val navItems = listOf(
        Triple(TopTab.TODAY, Icons.Rounded.WbSunny, R.string.nav_today),
        Triple(TopTab.TASKS, Icons.Rounded.CheckCircleOutline, R.string.nav_tasks),
        Triple(TopTab.NOTES, Icons.Rounded.Description, R.string.nav_notes),
        Triple(TopTab.INTERESTS, Icons.Rounded.Interests, R.string.nav_interests),
        Triple(TopTab.MORE, Icons.Rounded.MoreHoriz, R.string.nav_more)
    )

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 2.dp
    ) {
        navItems.forEach { (tab, icon, labelRes) ->
            val selected = currentTab == tab
            val label = stringResource(labelRes)
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/* ==================== Notion-Style Today Screen ==================== */

@Composable
fun TodayScreen(
    viewModel: NotoViewModel,
    isPersian: Boolean,
    onOpenNote: (NoteEntity) -> Unit,
    onNewNote: () -> Unit,
    onOpenTask: (TaskEntity) -> Unit,
    onNewTask: () -> Unit
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val recentNotes by viewModel.recentNotes.collectAsStateWithLifecycle()
    var quickTaskTitle by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Clean Minimal Header (Notion Style)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.today_headline),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isPersian) "همه‌چی سر جای خودش" else "Everything in its place",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Quick Capture Task Input (TickTick Style)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickTaskTitle,
                        onValueChange = { quickTaskTitle = it },
                        placeholder = { Text(stringResource(R.string.task_title_hint)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (quickTaskTitle.isNotBlank()) {
                                viewModel.quickAddTodayTask(quickTaskTitle)
                                quickTaskTitle = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // Tasks Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.today_tasks_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onNewTask) {
                    Text("+ " + stringResource(R.string.tasks_add))
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.today_empty_tasks),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(tasks.take(5), key = { it.id }) { task ->
                TaskItemCard(
                    task = task,
                    onToggle = { viewModel.toggleTaskCompleted(task) },
                    onClick = { onOpenTask(task) }
                )
            }
        }

        // Notes Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.today_notes_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onNewNote) {
                    Text("+ " + stringResource(R.string.notes_add))
                }
            }
        }

        if (recentNotes.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.today_empty_notes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentNotes.take(4), key = { it.id }) { note ->
                InteractiveNoteCard(
                    note = note,
                    onClick = { onOpenNote(note) },
                    onToggleCheckline = { lineIdx ->
                        val updatedBody = toggleChecklineInBody(note.body, lineIdx)
                        viewModel.saveNote(id = note.id, title = note.title, body = updatedBody, projectId = note.projectId)
                    }
                )
            }
        }
    }
}

/* ==================== Tasks Screen ==================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    viewModel: NotoViewModel,
    isPersian: Boolean,
    onOpenTask: (TaskEntity) -> Unit,
    onNewTask: () -> Unit
) {
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    var filterMode by remember { mutableStateOf(0) }

    val filteredTasks = remember(tasks, filterMode) {
        when (filterMode) {
            1 -> tasks.filter { !it.isCompleted }
            2 -> tasks.filter { it.isCompleted }
            else -> tasks
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tasks_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewTask,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filterMode == 0,
                        onClick = { filterMode = 0 },
                        label = { Text(stringResource(R.string.filter_all)) }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == 1,
                        onClick = { filterMode = 1 },
                        label = { Text(stringResource(R.string.filter_pending)) }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == 2,
                        onClick = { filterMode = 2 },
                        label = { Text(stringResource(R.string.filter_done)) }
                    )
                }
            }

            if (filteredTasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.tasks_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredTasks, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            onToggle = { viewModel.toggleTaskCompleted(task) },
                            onClick = { onOpenTask(task) }
                        )
                    }
                }
            }
        }
    }
}

/* ==================== Notes Screen ==================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotoViewModel,
    isPersian: Boolean,
    onOpenNote: (NoteEntity) -> Unit,
    onNewNote: () -> Unit
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }

    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) notes
        else notes.filter { it.title.contains(searchQuery, true) || it.body.contains(searchQuery, true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notes_title), fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewNote,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.notes_search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            if (filteredNotes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.notes_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 80.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredNotes, key = { it.id }) { note ->
                        InteractiveNoteCard(
                            note = note,
                            onClick = { onOpenNote(note) },
                            onToggleCheckline = { lineIdx ->
                                val updatedBody = toggleChecklineInBody(note.body, lineIdx)
                                viewModel.saveNote(id = note.id, title = note.title, body = updatedBody, projectId = note.projectId)
                            }
                        )
                    }
                }
            }
        }
    }
}

/* ==================== Interactive Note Card (Notion Block Style) ==================== */

@Composable
fun InteractiveNoteCard(
    note: NoteEntity,
    onClick: () -> Unit,
    onToggleCheckline: (Int) -> Unit
) {
    val parsedLines = remember(note.body) { parseNoteLines(note.body) }
    val checklistItems = remember(parsedLines) { parsedLines.filter { it.isChecklist } }
    val completedCount = remember(checklistItems) { checklistItems.count { it.isChecked } }
    val totalCount = checklistItems.size

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = note.title.ifBlank { "بدون عنوان" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (totalCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "$completedCount/$totalCount",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (totalCount > 0) {
                LinearProgressIndicator(
                    progress = { if (totalCount > 0) completedCount.toFloat() / totalCount else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                parsedLines.take(4).forEach { item ->
                    if (item.isChecklist) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleCheckline(item.lineIndex) }
                                .padding(vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = if (item.isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyMedium,
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else if (item.text.isNotBlank()) {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/* ==================== Distraction-Free Note Editor ==================== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    initialNote: NoteEntity?,
    onClose: () -> Unit,
    onSave: (id: Long, title: String, body: String) -> Unit,
    onDelete: (id: Long) -> Unit
) {
    var title by remember { mutableStateOf(initialNote?.title.orEmpty()) }
    var body by remember { mutableStateOf(initialNote?.body.orEmpty()) }
    var isInteractiveMode by remember { mutableStateOf(false) }

    val noteId = initialNote?.id ?: 0L
    val parsedLines = remember(body) { parseNoteLines(body) }

    // Back button saves the note (same as the save icon), so nothing is lost.
    BackHandler {
        if (title.isNotBlank() || body.isNotBlank()) {
            onSave(noteId, title.trim(), body.trim())
        } else {
            onClose()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (noteId == 0L) stringResource(R.string.notes_add) else stringResource(R.string.notes_edit),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (title.isNotBlank() || body.isNotBlank()) {
                            onSave(noteId, title.trim(), body.trim())
                        } else {
                            onClose()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    TextButton(onClick = { isInteractiveMode = !isInteractiveMode }) {
                        Text(if (isInteractiveMode) "ویرایش متن" else "حالت تیک‌زدن")
                    }
                    if (noteId != 0L) {
                        IconButton(onClick = { onDelete(noteId) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { onSave(noteId, title.trim(), body.trim()) }) {
                        Text(stringResource(R.string.dialog_save), fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            if (!isInteractiveMode) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.imePadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                val prefix = if (body.isEmpty() || body.endsWith("\n")) "- [ ] " else "\n- [ ] "
                                body += prefix
                            }
                        ) {
                            Icon(Icons.Rounded.CheckBox, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("چک‌لیست")
                        }
                        TextButton(
                            onClick = {
                                val prefix = if (body.isEmpty() || body.endsWith("\n")) "• " else "\n• "
                                body += prefix
                            }
                        ) {
                            Icon(Icons.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("لیست")
                        }
                        TextButton(
                            onClick = {
                                val prefix = if (body.isEmpty() || body.endsWith("\n")) "1. " else "\n1. "
                                body += prefix
                            }
                        ) {
                            Icon(Icons.Rounded.FormatListNumbered, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("شماره")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { Text(stringResource(R.string.note_title_hint), style = MaterialTheme.typography.titleLarge) },
                textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (isInteractiveMode) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(parsedLines, key = { it.lineIndex }) { item ->
                        if (item.isChecklist) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { body = toggleChecklineInBody(body, item.lineIndex) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isChecked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (item.isChecked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Text(
                                text = item.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                TextField(
                    value = body,
                    onValueChange = { body = it },
                    placeholder = { Text(stringResource(R.string.note_content_hint)) },
                    textStyle = MaterialTheme.typography.bodyLarge,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/* ==================== Task Item Card & Editor ==================== */

@Composable
fun TaskItemCard(
    task: TaskEntity,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onToggle) {
                    Icon(
                        imageVector = if (task.isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (task.isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    if (!task.dueDateIso.isNullOrBlank()) {
                        Text(
                            text = task.dueDateIso,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    initialTask: TaskEntity?,
    isPersian: Boolean,
    onDismiss: () -> Unit,
    onSave: (id: Long, title: String, dueDate: String?) -> Unit,
    onDelete: (id: Long) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title.orEmpty()) }
    val taskId = initialTask?.id ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (taskId == 0L) stringResource(R.string.tasks_add) else stringResource(R.string.tasks_edit))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.task_title_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(taskId, title.trim(), initialTask?.dueDateIso)
                    }
                }
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            Row {
                if (taskId != 0L) {
                    TextButton(onClick = { onDelete(taskId) }) {
                        Text(stringResource(R.string.dialog_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            }
        }
    )
}
