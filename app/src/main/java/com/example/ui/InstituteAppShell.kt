package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.DemoBadge
import com.example.ui.components.StatusPill
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.InstituteUiState
import com.example.viewmodel.InstituteViewModel
import com.example.viewmodel.NavSection
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstituteAppShell(
    viewModel: InstituteViewModel,
    adminName: String,
    adminEmail: String,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedSection by viewModel.selectedSection.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                duration = SnackbarDuration.Short
            )
        }
    }

    BackHandler(enabled = selectedSection != NavSection.DASHBOARD) {
        viewModel.selectSection(NavSection.DASHBOARD)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasOffWhite)
    ) {
        val isWide = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            SidebarContent(
                instituteName = state.settings.instituteName,
                activeSession = state.settings.activeSession,
                hasDemoData = state.hasDemoData,
                selectedSection = selectedSection,
                adminName = adminName,
                adminEmail = adminEmail,
                onSelect = { section ->
                    viewModel.selectSection(section)
                    if (!isWide) {
                        scope.launch { drawerState.close() }
                    }
                }
            )
        }

        val mainContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = CanvasOffWhite,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = PureWhite,
                            titleContentColor = CharcoalInk
                        ),
                        navigationIcon = {
                            if (!isWide) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Menu,
                                        contentDescription = "Open navigation menu",
                                        tint = CharcoalInk
                                    )
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = selectedSection.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = CharcoalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${state.settings.instituteName} • ${state.settings.activeSession}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            if (state.hasDemoData) {
                                DemoBadge(modifier = Modifier.padding(end = 6.dp))
                            }
                            if (selectedSection != NavSection.SETTINGS) {
                                IconButton(
                                    onClick = { viewModel.selectSection(NavSection.SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Institute Settings",
                                        tint = SlateSecondary
                                    )
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    HorizontalDivider(color = SurfaceFog, thickness = 1.dp)

                    if (state.isMutating || state.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(2.5.dp),
                            color = IceBluePrimary,
                            trackColor = IceBlueContainer
                        )
                    }

                    state.errorMessage?.let { err ->
                        Surface(
                            color = RoseBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, RoseText.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = RoseText, modifier = Modifier.size(18.dp))
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = RoseText)
                                }
                                IconButton(onClick = { viewModel.clearError() }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Dismiss error", tint = RoseText, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        ModuleRouter(
                            section = selectedSection,
                            state = state,
                            viewModel = viewModel,
                            isWide = isWide,
                            adminName = adminName,
                            adminEmail = adminEmail,
                            onSignOut = onSignOut
                        )
                    }
                }
            }
        }

        if (isWide) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        modifier = Modifier.width(268.dp),
                        drawerContainerColor = PureWhite
                    ) {
                        drawerContent()
                    }
                },
                content = mainContent
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(284.dp),
                        drawerContainerColor = PureWhite
                    ) {
                        drawerContent()
                    }
                },
                content = mainContent
            )
        }
    }
}

@Composable
private fun SidebarContent(
    instituteName: String,
    activeSession: String,
    hasDemoData: Boolean,
    selectedSection: NavSection,
    adminName: String,
    adminEmail: String,
    onSelect: (NavSection) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureWhite)
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Vertical))
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ok_vision_logo_icon_1796103493829),
                contentDescription = "OK Vision Institute logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = instituteName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = CharcoalInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(text = "Session $activeSession")
                    if (hasDemoData) DemoBadge()
                }
            }
        }

        HorizontalDivider(color = SurfaceFog, thickness = 1.dp)

        // All 17 Navigation Items in Exact Requested Order
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(NavSection.entries, key = { it.name }) { section ->
                val selected = section == selectedSection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) IceBlueContainer else PureWhite)
                        .clickable { onSelect(section) }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                        .testTag("nav_${section.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = iconForSection(section),
                        contentDescription = section.title,
                        tint = if (selected) IceBluePrimary else SlateSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) IceBlueDeep else CharcoalInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        HorizontalDivider(color = SurfaceFog, thickness = 1.dp)

        // Admin Footer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(NavSection.SETTINGS) }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(IceBlueContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = adminName.firstOrNull()?.uppercase() ?: "A",
                    style = MaterialTheme.typography.labelLarge,
                    color = IceBlueDeep
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = adminName.ifBlank { "Institute Admin" },
                    style = MaterialTheme.typography.labelLarge,
                    color = CharcoalInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = adminEmail.ifBlank { "Admin Portal" },
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ModuleRouter(
    section: NavSection,
    state: InstituteUiState,
    viewModel: InstituteViewModel,
    isWide: Boolean,
    adminName: String,
    adminEmail: String,
    onSignOut: () -> Unit
) {
    when (section) {
        NavSection.DASHBOARD -> DashboardScreen(state, viewModel, isWide)
        NavSection.STUDENTS -> StudentsScreen(state, viewModel)
        NavSection.ADMISSIONS -> AdmissionsScreen(state, viewModel)
        NavSection.CLASSES_SUBJECTS -> ClassesSubjectsScreen(state, viewModel)
        NavSection.TEACHERS_STAFF -> TeachersStaffScreen(state, viewModel)
        NavSection.ATTENDANCE -> AttendanceScreen(state, viewModel)
        NavSection.FEES_PAYMENTS -> FeesPaymentsScreen(state, viewModel)
        NavSection.EXAMS_RESULTS -> ExamsResultsScreen(state, viewModel)
        NavSection.HOMEWORK -> HomeworkScreen(state, viewModel)
        NavSection.STUDY_MATERIALS -> StudyMaterialsScreen(state, viewModel)
        NavSection.LIBRARY -> LibraryScreen(state, viewModel)
        NavSection.TIMETABLE_CALENDAR -> TimetableCalendarScreen(state, viewModel)
        NavSection.ANNOUNCEMENTS -> AnnouncementsScreen(state, viewModel)
        NavSection.EXPENSES_ACCOUNTS -> ExpensesAccountsScreen(state, viewModel)
        NavSection.INVENTORY -> InventoryScreen(state, viewModel)
        NavSection.REPORTS_ANALYTICS -> ReportsAnalyticsScreen(state, viewModel)
        NavSection.SETTINGS -> SettingsScreen(state, viewModel, adminName, adminEmail, onSignOut)
    }
}

private fun iconForSection(section: NavSection): ImageVector = when (section) {
    NavSection.DASHBOARD -> Icons.Outlined.Dashboard
    NavSection.STUDENTS -> Icons.Outlined.Groups
    NavSection.ADMISSIONS -> Icons.Outlined.PersonAdd
    NavSection.CLASSES_SUBJECTS -> Icons.Outlined.Class
    NavSection.TEACHERS_STAFF -> Icons.Outlined.School
    NavSection.ATTENDANCE -> Icons.Outlined.FactCheck
    NavSection.FEES_PAYMENTS -> Icons.Outlined.Payments
    NavSection.EXAMS_RESULTS -> Icons.Outlined.Assessment
    NavSection.HOMEWORK -> Icons.Outlined.Assignment
    NavSection.STUDY_MATERIALS -> Icons.Outlined.MenuBook
    NavSection.LIBRARY -> Icons.Outlined.LocalLibrary
    NavSection.TIMETABLE_CALENDAR -> Icons.Outlined.CalendarMonth
    NavSection.ANNOUNCEMENTS -> Icons.Outlined.Campaign
    NavSection.EXPENSES_ACCOUNTS -> Icons.Outlined.ReceiptLong
    NavSection.INVENTORY -> Icons.Outlined.Inventory2
    NavSection.REPORTS_ANALYTICS -> Icons.Outlined.Analytics
    NavSection.SETTINGS -> Icons.Outlined.Settings
}
