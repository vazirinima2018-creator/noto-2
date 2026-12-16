package com.nimavaziri.noto.ui
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.ProjectEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.data.preferences.UserPreferences
import com.nimavaziri.noto.data.repository.UnifiedSearchResult
import com.nimavaziri.noto.domain.link.LinkCandidate
import com.nimavaziri.noto.domain.link.SuggestedLinkMatcher
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.domain.time.JalaliCalendar
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.online.OnlineGateway
import com.nimavaziri.noto.reminder.TaskReminderScheduler
import java.time.LocalDate
import java.time.LocalTime

enum class TopTab { TODAY, TASKS, NOTES, INTERESTS, MORE }
enum class TasksSubView { INBOX, TODAY, UPCOMING }

private val StartupBackground = Color(0xFFF7F8F5)
private val StartupSlogan = Color(0xFF286B5D)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NotoApp(
    viewModel: NotoViewModel,
    onlineGateway: OnlineGateway
) {
    val appReady by viewModel.appReady.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val recentNotes by viewModel.recentNotes.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val financeTransactions by viewModel.financeTransactions.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isPersian = prefs.languageTag.startsWith("fa")
    val todayIso = remember { viewModel.todayIso() }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }
    if (!appReady || !prefs.isLoaded) {
        StartupSplashView()
        return
    }
    // MODULE 1: Show First-Launch Profile Creation ONLY on first launch (never repeats unless reset)
    if (!prefs.hasCompletedOnboarding) {
        FirstLaunchOnboardingScreen(
            isPersian = isPersian,
            onComplete = { fullName, avatarId, auraId ->
                viewModel.completeFirstLaunchProfile(fullName, avatarId, auraId)
            }
        )
        return
    }
    var currentTab by rememberSaveable { mutableStateOf(TopTab.TODAY) }
    var moreSubRoute by rememberSaveable { mutableStateOf<MoreDestination?>(null) }
    var showAddChooser by rememberSaveable { mutableStateOf(false) }
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var showProfileSheet by rememberSaveable { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var creatingNewTask by rememberSaveable { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var creatingNewNote by rememberSaveable { mutableStateOf(false) }
    var starterPrefillTitle by rememberSaveable { mutableStateOf("") }
    var starterPrefillBody by rememberSaveable { mutableStateOf("") }
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_noto_lockup),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier.height(26.dp),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = { showProfileSheet = true },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .widthIn(max = 172.dp)
                    ) {
                        FantasyVectorAvatar(
                            avatarId = prefs.userAvatarId,
                            auraId = prefs.userAuraId,
                            size = 30.dp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = prefs.userFullName.ifBlank {
                                if (isPersian) "پروفایل" else "Profile"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val searchDesc = stringResource(R.string.action_search)
                    IconButton(
                        onClick = { showSearchSheet = true },
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics { contentDescription = searchDesc }
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    }
                }
            )
        },
        floatingActionButton = {
            if (!creatingNewNote && editingNote == null &&
                currentTab != TopTab.INTERESTS &&
                (currentTab != TopTab.MORE || moreSubRoute == null)
            ) {
                ExtendedFloatingActionButton(
                    onClick = { showAddChooser = true },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.fab_add)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        },
        bottomBar = {
            if (!creatingNewNote && editingNote == null) {
                GlassBottomNavigationBar(
                    currentTab = currentTab,
                    onSelectTab = { selected ->
                        currentTab = selected
                        moreSubRoute = null
                    }
                )
            }
        }
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                when {
                    creatingNewNote || editingNote != null -> {
                        NoteEditorScreen(
                            existing = editingNote,
                            initialTitle = starterPrefillTitle,
                            initialBody = starterPrefillBody,
                            projects = projects,
                            allTasks = tasks,
                            onSave = { id, title, body, pid ->
                                viewModel.saveNote(id, title, body, pid)
                                creatingNewNote = false
                                editingNote = null
                                starterPrefillTitle = ""
                                starterPrefillBody = ""
                            },
                            onDelete = { id ->
                                viewModel.deleteNote(id)
                                creatingNewNote = false
                                editingNote = null
                            },
                            onLinkTask = { taskId, noteId -> viewModel.linkTaskToNote(taskId, noteId) },
                            onCancel = {
                                creatingNewNote = false
                                editingNote = null
                                starterPrefillTitle = ""
                                starterPrefillBody = ""
                            }
                        )
                    }
                    currentTab == TopTab.TODAY -> {
                        TodayScreen(
                            prefs = prefs,
                            todayIso = todayIso,
                            isPersian = isPersian,
                            tasks = tasks,
                            recentNotes = recentNotes,
                            notesById = notes.associateBy { it.id },
                            showPodcastShortcut = prefs.showPodcastShortcutOnToday,
                            onEditProfile = { showProfileSheet = true },
                            onQuickAdd = viewModel::quickAddTodayTask,
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onEditTask = { editingTask = it },
                            onOpenNote = { editingNote = it },
                            onOpenSweetThoughts = {
                                currentTab = TopTab.MORE
                                moreSubRoute = MoreDestination.SWEET_THOUGHTS
                            },
                            onOpenPodcast = {
                                currentTab = TopTab.MORE
                                moreSubRoute = MoreDestination.PODCAST
                            }
                        )
                    }
                    currentTab == TopTab.TASKS -> {
                        TasksScreen(
                            prefs = prefs,
                            todayIso = todayIso,
                            isPersian = isPersian,
                            tasks = tasks,
                            projects = projects,
                            notesById = notes.associateBy { it.id },
                            onEditProfile = { showProfileSheet = true },
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onEditTask = { editingTask = it },
                            onNewTask = { creatingNewTask = true },
                            onCreateProject = { name -> viewModel.saveProject(name, "#286B5D") }
                        )
                    }
                    currentTab == TopTab.NOTES -> {
                        NotesScreen(
                            prefs = prefs,
                            isPersian = isPersian,
                            notes = notes,
                            projectsById = projects.associateBy { it.id },
                            onEditProfile = { showProfileSheet = true },
                            onNewNote = {
                                starterPrefillTitle = ""
                                starterPrefillBody = ""
                                creatingNewNote = true
                            },
                            onPickStarter = { t, b ->
                                starterPrefillTitle = t
                                starterPrefillBody = b
                                creatingNewNote = true
                            },
                            onOpenNote = { editingNote = it },
                            onOpenSearch = { showSearchSheet = true }
                        )
                    }
                    currentTab == TopTab.INTERESTS -> {
                        InterestsHubScreen(
                            prefs = prefs,
                            todayIso = todayIso,
                            isPersian = isPersian,
                            interests = interests,
                            transactions = financeTransactions,
                            onEditProfile = { showProfileSheet = true },
                            onAddInterest = viewModel::addInterest,
                            onCycleStatus = viewModel::cycleInterestStatus,
                            onUpdateRating = viewModel::updateInterestRating,
                            onDeleteInterest = viewModel::deleteInterest,
                            onAddTransaction = viewModel::addFinanceTransaction,
                            onDeleteTransaction = viewModel::deleteFinanceTransaction
                        )
                    }
                    currentTab == TopTab.MORE -> {
                        MoreContainerScreen(
                            destination = moreSubRoute,
                            onSelectDestination = { moreSubRoute = it },
                            viewModel = viewModel,
                            onlineGateway = onlineGateway,
                            prefs = prefs,
                            onEditProfile = { showProfileSheet = true }
                        )
                    }
                }
            }
        }
    }
    if (showProfileSheet) {
        ProfileEditorSheet(
            prefs = prefs,
            isPersian = isPersian,
            onDismiss = { showProfileSheet = false },
            onSave = { fullName, roleTitle, city, bioMotto, avatarId, auraId ->
                viewModel.updateUserProfile(fullName, roleTitle, city, bioMotto, avatarId, auraId)
                showProfileSheet = false
            }
        )
    }
    if (showAddChooser) {
        ModalBottomSheet(onDismissRequest = { showAddChooser = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.fab_choose_title),
                    style = MaterialTheme.typography.titleMedium
                )
                Button(
                    onClick = {
                        showAddChooser = false
                        creatingNewTask = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_new_task))
                }
                OutlinedButton(
                    onClick = {
                        showAddChooser = false
