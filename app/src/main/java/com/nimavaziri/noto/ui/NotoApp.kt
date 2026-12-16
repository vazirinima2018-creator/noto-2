package com.nimavaziri.noto.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.*
import com.nimavaziri.noto.viewmodel.NotoViewModel
import java.text.SimpleDateFormat
import java.util.*

enum class NotoTab {
    TODAY, TASKS, NOTES, INTERESTS, MORE
}

data class NoteCheckItem(
    val lineIndex: Int,
    val isChecked: Boolean,
    val text: String
)

fun parseNoteChecklistItems(body: String): List<NoteCheckItem> {
    if (body.isBlank()) return emptyList()
    val items = mutableListOf<NoteCheckItem>()
    body.lines().forEachIndexed { index, line ->
        val trimmed = line.trimStart()
        when {
            trimmed.startsWith("- [x] ", true) || trimmed.startsWith("[x] ", true) -> {
                val prefixLen = if (trimmed.startsWith("- [x] ", true)) 6 else 4
                items.add(NoteCheckItem(index, true, trimmed.substring(prefixLen)))
            }
            trimmed.startsWith("- [ ] ") || trimmed.startsWith("[ ] ") -> {
                val prefixLen = if (trimmed.startsWith("- [ ] ")) 6 else 4
                items.add(NoteCheckItem(index, false, trimmed.substring(prefixLen)))
            }
        }
    }
    return items
}

fun toggleChecklistLineInBody(body: String, lineIndex: Int): String {
    val lines = body.lines().toMutableList()
    if (lineIndex in lines.indices) {
        val line = lines[lineIndex]
        val trimmed = line.trimStart()
        val leadingSpaces = line.substring(0, line.length - trimmed.length)
        val newLine = when {
            trimmed.startsWith("- [x] ", true) -> leadingSpaces + "- [ ] " + trimmed.substring(6)
            trimmed.startsWith("[x] ", true) -> leadingSpaces + "[ ] " + trimmed.substring(4)
            trimmed.startsWith("- [ ] ") -> leadingSpaces + "- [x] " + trimmed.substring(6)
            trimmed.startsWith("[ ] ") -> leadingSpaces + "[x] " + trimmed.substring(4)
            else -> line
        }
        lines[lineIndex] = newLine
    }
    return lines.joinToString("\n")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotoApp(viewModel: NotoViewModel) {
    val context = LocalContext.current
    var currentTab by remember { mutableStateOf(NotoTab.TODAY) }
    var showSweetThoughts by remember { mutableStateOf(false) }

    // State collections from ViewModel
    val tasks by viewModel.tasks.collectAsState(initial = emptyList())
    val notes by viewModel.notes.collectAsState(initial = emptyList())
    val projects by viewModel.projects.collectAsState(initial = emptyList())
    val tags by viewModel.tags.collectAsState(initial = emptyList())
    val interests by viewModel.interests.collectAsState(initial = emptyList())
    val transactions by viewModel.transactions.collectAsState(initial = emptyList())
    val prefs by viewModel.preferences.collectAsState(initial = UserPreferences())

    // Dialog & Editing States
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var isTaskEditorOpen by remember { mutableStateOf(false) }

    var editingNote by remember { mutableStateOf<Note?>(null) }
    var isNoteEditorOpen by remember { mutableStateOf(false) }

    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    if (showSweetThoughts) {
        SweetThoughtsScreen(
            viewModel = viewModel,
            onBack = { showSweetThoughts = false }
        )
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == NotoTab.TODAY,
                    onClick = { currentTab = NotoTab.TODAY },
                    icon = {
                        Icon(
                            if (currentTab == NotoTab.TODAY) Icons.Filled.Today else Icons.Outlined.Today,
                            contentDescription = stringResource(R.string.tab_today)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_today), fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == NotoTab.TASKS,
                    onClick = { currentTab = NotoTab.TASKS },
                    icon = {
                        Icon(
                            if (currentTab == NotoTab.TASKS) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = stringResource(R.string.tab_tasks)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_tasks), fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == NotoTab.NOTES,
                    onClick = { currentTab = NotoTab.NOTES },
                    icon = {
                        Icon(
                            if (currentTab == NotoTab.NOTES) Icons.Filled.Description else Icons.Outlined.Description,
                            contentDescription = stringResource(R.string.tab_notes)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_notes), fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == NotoTab.INTERESTS,
                    onClick = { currentTab = NotoTab.INTERESTS },
                    icon = {
                        Icon(
                            if (currentTab == NotoTab.INTERESTS) Icons.Filled.Headphones else Icons.Outlined.Headphones,
                            contentDescription = stringResource(R.string.tab_interests)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_interests), fontSize = 12.sp) }
                )
                NavigationBarItem(
                    selected = currentTab == NotoTab.MORE,
                    onClick = { currentTab = NotoTab.MORE },
                    icon = {
                        Icon(
                            if (currentTab == NotoTab.MORE) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz,
                            contentDescription = stringResource(R.string.tab_more)
                        )
                    },
                    label = { Text(stringResource(R.string.tab_more), fontSize = 12.sp) }
                )
            }
        },
        floatingActionButton = {
            when (currentTab) {
                NotoTab.TODAY, NotoTab.TASKS -> {
                    FloatingActionButton(
                        onClick = {
                            editingTask = null
                            isTaskEditorOpen = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_task))
                    }
                }
                NotoTab.NOTES -> {
                    FloatingActionButton(
                        onClick = {
                            editingNote = null
                            isNoteEditorOpen = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = CircleShape
                    ) {
                        Icon(Icons.Default.EditNote, contentDescription = stringResource(R.string.add_note))
                    }
                }
                else -> {}
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (currentTab) {
                NotoTab.TODAY -> {
                    TodayTabContent(
                        tasks = tasks,
                        notes = notes,
                        todayIso = todayIso,
                        onToggleTask = { task ->
                            viewModel.toggleTaskStatus(task.id, task.status != TaskStatus.COMPLETED)
                        },
                        onEditTask = { task ->
                            editingTask = task
                            isTaskEditorOpen = true
                        },
                        onQuickAddTask = { title ->
                            viewModel.addTask(
                                Task(
                                    title = title,
                                    dueDate = todayIso,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        },
                        onToggleNoteChecklist = { note, lineIdx ->
                            val updatedBody = toggleChecklistLineInBody(note.body, lineIdx)
                            viewModel.updateNote(note.copy(body = updatedBody, updatedAt = System.currentTimeMillis()))
                        },
                        onEditNote = { note ->
                            editingNote = note
                            isNoteEditorOpen = true
                        }
                    )
                }

                NotoTab.TASKS -> {
                    TasksTabContent(
                        tasks = tasks,
                        projects = projects,
                        onToggleTask = { task ->
                            viewModel.toggleTaskStatus(task.id, task.status != TaskStatus.COMPLETED)
                        },
                        onEditTask = { task ->
                            editingTask = task
                            isTaskEditorOpen = true
                        },
                        onDeleteTask = { task ->
                            viewModel.deleteTask(task.id)
                        },
                        onQuickAddTask = { title ->
                            viewModel.addTask(
                                Task(
                                    title = title,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }
                    )
                }

                NotoTab.NOTES -> {
                    NotesTabContent(
                        notes = notes,
                        projects = projects,
                        onEditNote = { note ->
                            editingNote = note
                            isNoteEditorOpen = true
                        },
                        onTogglePin = { note ->
                            viewModel.updateNote(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
                        },
                        onDeleteNote = { note ->
                            viewModel.deleteNote(note.id)
                        },
                        onToggleChecklist = { note, lineIdx ->
                            val updatedBody = toggleChecklistLineInBody(note.body, lineIdx)
                            viewModel.updateNote(note.copy(body = updatedBody, updatedAt = System.currentTimeMillis()))
                        }
                    )
                }

                NotoTab.INTERESTS -> {
                    InterestsHubScreen(
                        prefs = prefs,
                        todayIso = todayIso,
                        interests = interests,
                        transactions = transactions,
                        onEditProfile = { currentTab = NotoTab.MORE },
                        onAddInterest = { viewModel.addInterest(it) },
                        onCycleStatus = { id, nextStatus -> viewModel.cycleInterestStatus(id, nextStatus) },
                        onUpdateRating = { id, rating -> viewModel.updateInterestRating(id, rating) },
                        onDeleteInterest = { id -> viewModel.deleteInterest(id) },
                        onAddTransaction = { viewModel.addTransaction(it) },
                        onDeleteTransaction = { id -> viewModel.deleteTransaction(id) }
                    )
                }

                NotoTab.MORE -> {
                    MoreScreensHost(
                        viewModel = viewModel,
                        onNavigateToSweetThoughts = { showSweetThoughts = true }
                    )
                }
            }
        }
    }

    // Task Editor Sheet / Dialog
    if (isTaskEditorOpen) {
        TaskEditorDialog(
            task = editingTask,
            projects = projects,
            todayIso = todayIso,
            onDismiss = { isTaskEditorOpen = false },
            onSave = { updatedTask ->
                if (editingTask == null) {
                    viewModel.addTask(updatedTask)
                } else {
                    viewModel.updateTask(updatedTask)
                }
                isTaskEditorOpen = false
            }
        )
    }

    // Note Editor Sheet / Dialog
    if (isNoteEditorOpen) {
        NoteEditorDialog(
            note = editingNote,
            projects = projects,
            onDismiss = { isNoteEditorOpen = false },
            onSave = { updatedNote ->
                if (editingNote == null) {
                    viewModel.addNote(updatedNote)
                } else {
                    viewModel.updateNote(updatedNote)
                }
                isNoteEditorOpen = false
            }
        )
    }
}

// ==========================================
// 1. TODAY TAB (MINIMAL NOTION STYLE - NO AVATAR)
// ==========================================
@Composable
fun TodayTabContent(
    tasks: List<Task>,
    notes: List<Note>,
    todayIso: String,
    onToggleTask: (Task) -> Unit,
    onEditTask: (Task) -> Unit,
    onQuickAddTask: (String) -> Unit,
    onToggleNoteChecklist: (Note, Int) -> Unit,
    onEditNote: (Note) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var quickTaskText by remember { mutableStateOf("") }

    val todayTasks = remember(tasks, todayIso) {
        tasks.filter { it.dueDate == todayIso || (it.status != TaskStatus.COMPLETED && it.dueDate != null && it.dueDate < todayIso) }
    }
    val completedCount = todayTasks.count { it.status == TaskStatus.COMPLETED }
    val pinnedNotes = remember(notes) { notes.filter { it.isPinned } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Clean Header
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.tab_today),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (todayTasks.isNotEmpty()) {
                    Text(
                        text = "$completedCount از ${todayTasks.size} کار انجام شده",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Add Bar (TickTick Style)
        item {
            OutlinedTextField(
                value = quickTaskText,
                onValueChange = { quickTaskText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.quick_add_task_hint), fontSize = 14.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    if (quickTaskText.isNotBlank()) {
                        IconButton(onClick = {
                            onQuickAddTask(quickTaskText.trim())
                            quickTaskText = ""
                            focusManager.clearFocus()
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (quickTaskText.isNotBlank()) {
                        onQuickAddTask(quickTaskText.trim())
                        quickTaskText = ""
                        focusManager.clearFocus()
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        // Today Tasks Section
        item {
            Text(
                text = "کارهای امروز",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (todayTasks.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(R.string.no_tasks_today),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(todayTasks, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    onToggle = { onToggleTask(task) },
                    onClick = { onEditTask(task) }
                )
            }
        }

        // Pinned Notes Quick Preview Section
        if (pinnedNotes.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "یادداشت‌های سنجاق‌شده",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(pinnedNotes, key = { it.id }) { note ->
                NoteCardItem(
                    note = note,
                    onClick = { onEditNote(note) },
                    onToggleChecklist = { lineIdx -> onToggleNoteChecklist(note, lineIdx) },
                    onTogglePin = null,
                    onDelete = null
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

// ==========================================
// 2. TASKS TAB (TICKTICK MINIMAL STYLE)
// ==========================================
@Composable
fun TasksTabContent(
    tasks: List<Task>,
    projects: List<Project>,
    onToggleTask: (Task) -> Unit,
    onEditTask: (Task) -> Unit,
    onDeleteTask: (Task) -> Unit,
    onQuickAddTask: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }
    var quickTaskText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val filteredTasks = remember(tasks, searchQuery, selectedProjectId) {
        tasks.filter { task ->
            val matchSearch = searchQuery.isBlank() || task.title.contains(searchQuery, ignoreCase = true) || (task.description?.contains(searchQuery, ignoreCase = true) == true)
            val matchProject = selectedProjectId == null || task.projectId == selectedProjectId
            matchSearch && matchProject
        }.sortedWith(compareBy<Task> { it.status == TaskStatus.COMPLETED }.thenByDescending { it.priority.ordinal })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Minimal Header
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.tab_tasks),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Quick Add Task Bar
        item {
            OutlinedTextField(
                value = quickTaskText,
                onValueChange = { quickTaskText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.quick_add_task_hint), fontSize = 14.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                trailingIcon = {
                    if (quickTaskText.isNotBlank()) {
                        IconButton(onClick = {
                            onQuickAddTask(quickTaskText.trim())
                            quickTaskText = ""
                            focusManager.clearFocus()
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (quickTaskText.isNotBlank()) {
                        onQuickAddTask(quickTaskText.trim())
                        quickTaskText = ""
                        focusManager.clearFocus()
                    }
                }),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        // Project Filter Chips
        if (projects.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = selectedProjectId == null,
                            onClick = { selectedProjectId = null },
                            label = { Text(stringResource(R.string.filter_all)) }
                        )
                    }
                    items(projects) { project ->
                        FilterChip(
                            selected = selectedProjectId == project.id,
                            onClick = { selectedProjectId = if (selectedProjectId == project.id) null else project.id },
                            label = { Text(project.name) }
                        )
                    }
                }
            }
        }

        if (filteredTasks.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_tasks_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredTasks, key = { it.id }) { task ->
                TaskCardItem(
                    task = task,
                    onToggle = { onToggleTask(task) },
                    onClick = { onEditTask(task) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

// ==========================================
// 3. NOTES TAB (NOTION BLOCK & CHECKLIST STYLE)
// ==========================================
@Composable
fun NotesTabContent(
    notes: List<Note>,
    projects: List<Project>,
    onEditNote: (Note) -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
    onToggleChecklist: (Note, Int) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedProjectId by remember { mutableStateOf<String?>(null) }

    val filteredNotes = remember(notes, searchQuery, selectedProjectId) {
        notes.filter { note ->
            val matchSearch = searchQuery.isBlank() || note.title.contains(searchQuery, ignoreCase = true) || note.body.contains(searchQuery, ignoreCase = true)
            val matchProject = selectedProjectId == null || note.projectId == selectedProjectId
            matchSearch && matchProject
        }.sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.updatedAt })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.tab_notes),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        // Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.search_hint), fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )
        }

        if (filteredNotes.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.no_notes_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredNotes, key = { it.id }) { note ->
                NoteCardItem(
                    note = note,
                    onClick = { onEditNote(note) },
                    onToggleChecklist = { lineIdx -> onToggleChecklist(note, lineIdx) },
                    onTogglePin = { onTogglePin(note) },
                    onDelete = { onDeleteNote(note) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

// ==========================================
// 4. TICKTICK TASK ROW CARD
// ==========================================
@Composable
fun TaskCardItem(
    task: Task,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val isCompleted = task.status == TaskStatus.COMPLETED
    val priorityColor = when (task.priority) {
        Priority.HIGH -> Color(0xFFE53935)
        Priority.MEDIUM -> Color(0xFFFB8C00)
        Priority.LOW -> Color(0xFF1E88E5)
        Priority.NONE -> MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circular TickTick Checkbox
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isCompleted) priorityColor else Color.Transparent)
                    .clickable(onClick = onToggle)
                    .then(
                        if (!isCompleted) Modifier.background(Color.Transparent) else Modifier
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.mark_complete),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .padding(2.dp)
                            .background(Color.Transparent)
                    ) {
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(2.dp, priorityColor),
                            color = Color.Transparent,
                            modifier = Modifier.fillMaxSize()
                        ) {}
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isCompleted) FontWeight.Normal else FontWeight.Medium,
                        textDecoration = if (isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (isCompleted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!task.dueDate.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = task.dueDate,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// 5. NOTION NOTE BLOCK CARD WITH CHECKLISTS
// ==========================================
@Composable
fun NoteCardItem(
    note: Note,
    onClick: () -> Unit,
    onToggleChecklist: (Int) -> Unit,
    onTogglePin: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val checklistItems = remember(note.body) { parseNoteChecklistItems(note.body) }
    val totalChecks = checklistItems.size
    val completedChecks = checklistItems.count { it.isChecked }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Note Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title.ifBlank { "بدون عنوان" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = stringResource(R.string.pin),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Checklist preview with interactive circles
            if (checklistItems.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                // Progress counter chip
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    Text(
                        text = "$completedChecks از $totalChecks انجام شد",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                // Show up to 4 checklist items directly on the card
                checklistItems.take(4).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(if (item.isChecked) MaterialTheme.colorScheme.primary else Color.Transparent)
                                .clickable { onToggleChecklist(item.lineIndex) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isChecked) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(12.dp)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                                    color = Color.Transparent,
                                    modifier = Modifier.fillMaxSize()
                                ) {}
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else if (note.body.isNotBlank()) {
                // Regular note text preview
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ==========================================
// 6. TASK EDITOR DIALOG
// ==========================================
@Composable
fun TaskEditorDialog(
    task: Task?,
    projects: List<Project>,
    todayIso: String,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit
) {
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var priority by remember { mutableStateOf(task?.priority ?: Priority.NONE) }
    var dueDate by remember { mutableStateOf(task?.dueDate ?: todayIso) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (task == null) stringResource(R.string.add_task) else stringResource(R.string.edit))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان کار") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("توضیحات (اختیاری)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("اولویت:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Priority.values().forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = {
                                Text(
                                    when (p) {
                                        Priority.HIGH -> stringResource(R.string.priority_high)
                                        Priority.MEDIUM -> stringResource(R.string.priority_medium)
                                        Priority.LOW -> stringResource(R.string.priority_low)
                                        Priority.NONE -> stringResource(R.string.priority_none)
                                    }
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val toSave = (task ?: Task(title = title)).copy(
                            title = title.trim(),
                            description = description.trim().ifBlank { null },
                            priority = priority,
                            dueDate = dueDate.ifBlank { null },
                            updatedAt = System.currentTimeMillis()
                        )
                        onSave(toSave)
                    }
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

// ==========================================
// 7. NOTE EDITOR DIALOG (WITH CHECKLIST INSERT)
// ==========================================
@Composable
fun NoteEditorDialog(
    note: Note?,
    projects: List<Project>,
    onDismiss: () -> Unit,
    onSave: (Note) -> Unit
) {
    var title by remember { mutableStateOf(note?.title ?: "") }
    var body by remember { mutableStateOf(note?.body ?: "") }
    var isPinned by remember { mutableStateOf(note?.isPinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (note == null) stringResource(R.string.add_note) else stringResource(R.string.edit))
                IconButton(onClick = { isPinned = !isPinned }) {
                    Icon(
                        imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.pin),
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان یادداشت") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Checklist insert helper button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    FilledTonalButton(
                        onClick = {
                            body = if (body.isBlank()) "- [ ] " else "$body\n- [ ] "
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.CheckBoxOutlineBlank, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+ چک‌لیست", fontSize = 12.sp)
                    }
                }

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("متن یا چک‌لیست...") },
                    minLines = 6,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() || body.isNotBlank()) {
                        val toSave = (note ?: Note(title = title, body = body)).copy(
                            title = title.trim(),
                            body = body.trim(),
                            isPinned = isPinned,
                            updatedAt = System.currentTimeMillis()
                        )
                        onSave(toSave)
                    }
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
