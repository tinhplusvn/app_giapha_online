package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.signOutUser
import com.example.data.model.FamilyPerson
import com.example.data.model.UiState
import com.example.notification.AnniversaryNotificationHelper
import com.example.ui.components.CreatePostSheet
import com.example.ui.components.EditClanDialog
import com.example.ui.components.EditMemberProfileDialog
import com.example.ui.components.PersonDetailSheet
import com.example.ui.components.PersonFormSheet
import com.example.ui.screens.AnniversaryScreen
import com.example.ui.screens.ClanSetupScreen
import com.example.ui.screens.ConnectScreen
import com.example.ui.screens.TreeScreen

private data class NavTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val APP_TABS = listOf(
    NavTab("Gia Phả", Icons.Filled.AccountTree, Icons.Outlined.AccountTree, "nav_tree"),
    NavTab("Ngày Giỗ", Icons.Filled.NotificationsActive, Icons.Outlined.NotificationsActive, "nav_anniversary"),
    NavTab("Kết Nối", Icons.Filled.Forum, Icons.Outlined.Forum, "nav_connect")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(viewModel: GiaPhaViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val clansState by viewModel.clansState.collectAsStateWithLifecycle()
    val activeClan by viewModel.activeClan.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val peopleState by viewModel.peopleState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val anniversaries by viewModel.upcomingAnniversaries.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val allPeople = (peopleState as? UiState.Success)?.data.orEmpty()
    val allMembers = (membersState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddClanScreen by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    var detailPerson by remember { mutableStateOf<FamilyPerson?>(null) }
    var showPersonForm by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<FamilyPerson?>(null) }
    var showCreatePost by remember { mutableStateOf(false) }
    var showEditMyProfile by remember { mutableStateOf(false) }
    var showEditClan by remember { mutableStateOf(false) }

    // Keep detail sheet synced with live Firestore updates
    val liveDetailPerson = detailPerson?.let { sel -> allPeople.firstOrNull { it.id == sel.id } ?: sel }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Automatically schedule/update local Android anniversary reminders whenever data changes
    LaunchedEffect(anniversaries, userProfile?.notificationsEnabled, userProfile?.reminderDaysBefore) {
        val enabled = userProfile?.notificationsEnabled ?: true
        val daysBefore = (userProfile?.reminderDaysBefore ?: 3L).toInt()
        AnniversaryNotificationHelper.syncReminders(
            context = context,
            anniversaries = anniversaries,
            notificationsEnabled = enabled,
            daysBefore = daysBefore
        )
    }

    // Back handler for secondary tabs / add clan screen
    BackHandler(enabled = showAddClanScreen || selectedTab != 0) {
        if (showAddClanScreen) {
            showAddClanScreen = false
        } else {
            selectedTab = 0
        }
    }

    val clans = (clansState as? UiState.Success)?.data.orEmpty()

    if (clansState is UiState.Loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (activeClan == null || showAddClanScreen) {
        Box(modifier = Modifier.fillMaxSize()) {
            ClanSetupScreen(
                initialDisplayName = userProfile?.displayName ?: viewModel.initialDisplayName,
                isBusy = isBusy,
                onCreateClan = { name, origin, motto, ownerName, starter ->
                    viewModel.createClan(name, origin, motto, ownerName, starter) {
                        showAddClanScreen = false
                    }
                },
                onJoinClan = { code, name, note ->
                    viewModel.joinClanByCode(code, name, note) {
                        showAddClanScreen = false
                    }
                },
                onSignOut = { signOutUser(credentialManager, scope) },
                showBackCancel = showAddClanScreen && activeClan != null,
                onCancel = { showAddClanScreen = false }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            )
        }
        return
    }

    val clan = activeClan!!
    val isOwner = clan.ownerId == viewModel.currentUserId

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    ),
                    title = {
                        Text(
                            text = clan.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    actions = {
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("top_menu_button")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Menu dòng họ")
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (clans.size > 1) {
                                    clans.forEach { c ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = (if (c.id == clan.id) "✓ " else "") + c.name
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) },
                                            onClick = {
                                                showOverflowMenu = false
                                                viewModel.selectClan(c.id)
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                }
                                DropdownMenuItem(
                                    text = { Text("Tạo hoặc tham gia dòng họ khác") },
                                    leadingIcon = { Icon(Icons.Filled.Add, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showAddClanScreen = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Đăng xuất") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Logout, null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }
                        }
                    }
                )
            },
            floatingActionButton = {
                if (selectedTab == 0) {
                    FloatingActionButton(
                        onClick = {
                            editingPerson = null
                            showPersonForm = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_person")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = "Thêm thành viên gia phả")
                    }
                }
            },
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        APP_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        APP_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        0 -> TreeScreen(
                            clan = clan,
                            isOwner = isOwner,
                            peopleState = peopleState,
                            onSelectPerson = { detailPerson = it },
                            onAddPerson = {
                                editingPerson = null
                                showPersonForm = true
                            },
                            onEditClan = { showEditClan = true }
                        )
                        1 -> AnniversaryScreen(
                            clanName = clan.name,
                            anniversaries = anniversaries,
                            userProfile = userProfile,
                            onUpdatePrefs = { enabled, days -> viewModel.updateNotificationPrefs(enabled, days) },
                            onTogglePersonReminder = { id, enabled -> viewModel.togglePersonReminder(id, enabled) },
                            onSelectPerson = { detailPerson = it },
                            onNotifyMessage = { viewModel.notify(it) }
                        )
                        2 -> ConnectScreen(
                            clan = clan,
                            currentUserId = viewModel.currentUserId,
                            isOwner = isOwner,
                            membersState = membersState,
                            postsState = postsState,
                            onToggleLike = { viewModel.togglePostLike(it) },
                            onDeletePost = { viewModel.deletePost(it) },
                            onOpenNewPost = { showCreatePost = true },
                            onEditMyProfile = { showEditMyProfile = true },
                            onNotify = { viewModel.notify(it) }
                        )
                    }
                }
            }
        }
    }

    // --- SHEETS & DIALOGS ---
    if (liveDetailPerson != null && !showPersonForm) {
        PersonDetailSheet(
            person = liveDetailPerson,
            allPeople = allPeople,
            clanName = clan.name,
            onDismiss = { detailPerson = null },
            onSelectPerson = { detailPerson = it },
            onEdit = {
                editingPerson = it
                detailPerson = null
                showPersonForm = true
            },
            onDelete = { p ->
                viewModel.deletePerson(p.id) { detailPerson = null }
            },
            onToggleReminder = { id, enabled -> viewModel.togglePersonReminder(id, enabled) }
        )
    }

    if (showPersonForm) {
        PersonFormSheet(
            editingPerson = editingPerson,
            allPeople = allPeople,
            isBusy = isBusy,
            onDismiss = {
                showPersonForm = false
                editingPerson = null
            },
            onSave = { existingId, fullName, roleLabel, generation, gender, lifeStatus, fatherId, motherId, spouseId, birthYear, birthDateText, deathYear, deathDateSolar, deathLunarDay, deathLunarMonth, hometown, branch, phone, bio, reminderEnabled ->
                viewModel.savePerson(
                    existingId, fullName, roleLabel, generation, gender, lifeStatus,
                    fatherId, motherId, spouseId, birthYear, birthDateText, deathYear,
                    deathDateSolar, deathLunarDay, deathLunarMonth, hometown, branch,
                    phone, bio, reminderEnabled
                ) {
                    showPersonForm = false
                    editingPerson = null
                }
            }
        )
    }

    if (showCreatePost) {
        CreatePostSheet(
            isBusy = isBusy,
            onDismiss = { showCreatePost = false },
            onSubmit = { cat, title, content, date ->
                viewModel.createPost(cat, title, content, date) {
                    showCreatePost = false
                }
            }
        )
    }

    if (showEditMyProfile) {
        val myMember = allMembers.firstOrNull { it.userId == viewModel.currentUserId }
        EditMemberProfileDialog(
            member = myMember,
            fallbackName = userProfile?.displayName ?: viewModel.initialDisplayName,
            isBusy = isBusy,
            onDismiss = { showEditMyProfile = false },
            onSave = { displayName, phone, relationNote ->
                viewModel.updateMyMemberProfile(displayName, phone, relationNote) {
                    showEditMyProfile = false
                }
            }
        )
    }

    if (showEditClan) {
        EditClanDialog(
            clan = clan,
            isBusy = isBusy,
            onDismiss = { showEditClan = false },
            onSave = { name, origin, motto ->
                viewModel.updateClanMetadata(name, origin, motto) {
                    showEditClan = false
                }
            }
        )
    }
}
