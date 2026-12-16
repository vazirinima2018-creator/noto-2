package com.nimavaziri.noto.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Interests
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.model.Note
import com.nimavaziri.noto.data.model.Task
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class TopTab {
    TODAY, TASKS, NOTES, INTERESTS, MORE
}

@Composable
fun NotoApp(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var showSplash by remember { mutableStateOf(true) }
    val currentTab by viewModel.currentTab.collectAsState()
    val isSearchOpen by viewModel.isSearchOpen.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val activeDetailScreen by viewModel.activeDetailScreen.collectAsState()

    val editingTask by viewModel.editingTask.collectAsState()
    val editingNote by viewModel.editingNote.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        delay(2000L)
        showSplash = false
    }

    if (showSplash) {
        SplashScreen(
            onSplashFinished = { showSplash = false }
        )
        return
    }

    BackHandler(enabled = isSearchOpen || activeDetailScreen != null || editingTask != null || editingNote != null) {
        when {
            editingNote != null -> viewModel.closeNoteEditor()
            editingTask != null -> viewModel.closeTaskEditor()
            activeDetailScreen != null -> viewModel.closeDetailScreen()
            isSearchOpen -> viewModel.closeSearch()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (activeDetailScreen == null && editingTask == null && editingNote == null) {
                NotoBottomNavigationBar(
                    currentTab = currentTab,
                    onSelectTab = { tab ->
                        if (isSearchOpen) viewModel.closeSearch()
                        viewModel.selectTab(tab)
                    }
                )
            }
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
                    onOpenTask = { task -> viewModel.openTaskEditor(task) },
                    onOpenNote = { note -> viewModel.openNoteEditor(note) }
                )
                TopTab.TASKS -> TasksScreen(
                    viewModel = viewModel,
                    onOpenTask = { task -> viewModel.openTaskEditor(task) }
                )
                TopTab.NOTES -> NotesScreen(
                    viewModel = viewModel,
                    onOpenNote = { note -> viewModel.openNoteEditor(note) }
                )
                TopTab.INTERESTS -> InterestsHubScreen(
                    viewModel = viewModel
                )
                TopTab.MORE -> MoreScreens(
                    viewModel = viewModel
                )
            }

            AnimatedVisibility(
                visible = editingTask != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                editingTask?.let { task ->
                    TaskEditorDialog(
                        task = task,
                        onDismiss = { viewModel.closeTaskEditor() },
                        onSave = { updatedTask ->
                            viewModel.saveTask(updatedTask)
                            viewModel.closeTaskEditor()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = if (task.id == 0L) "وظیفه جدید ایجاد شد" else "تغییرات ذخیره شد"
                                )
                            }
                        },
                        onDelete = { taskToDelete ->
                            viewModel.deleteTask(taskToDelete)
                            viewModel.closeTaskEditor()
                            scope.launch {
                                snackbarHostState.showSnackbar("وظیفه حذف شد")
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = editingNote != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                editingNote?.let { note ->
                    NoteEditorScreen(
                        note = note,
                        onClose = { viewModel.closeNoteEditor() },
                        onSave = { updatedNote ->
                            viewModel.saveNote(updatedNote)
                            viewModel.closeNoteEditor()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    message = if (note.id == 0L) "یادداشت ذخیره شد" else "تغییرات یادداشت ذخیره شد"
                                )
                            }
                        },
                        onDelete = { noteToDelete ->
                            viewModel.deleteNote(noteToDelete)
                            viewModel.closeNoteEditor()
                            scope.launch {
                                snackbarHostState.showSnackbar("یادداشت حذف شد")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotoBottomNavigationBar(
    currentTab: TopTab,
    onSelectTab = (TopTab) -> Unit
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
        tonalElevation = 3.dp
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
