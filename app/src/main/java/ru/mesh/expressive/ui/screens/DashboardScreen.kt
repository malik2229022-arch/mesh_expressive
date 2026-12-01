package ru.mesh.expressive.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.*
import ru.mesh.expressive.ui.components.ExpressiveChipSegmentedToggle
import ru.mesh.expressive.ui.components.ExpressiveHomeworkSegmentCard
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.components.computeNextSchoolDayInfo
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.components.formatRussianTasksRemaining
import ru.mesh.expressive.ui.components.formatWeightSuperscript
import ru.mesh.expressive.ui.components.matchesNextSchoolDay
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.DashboardDay
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

@Composable
fun DashboardScreen(
    viewModel: MeshMainViewModel,
    onNavigate: (MainTab) -> Unit
) {
    val profile by viewModel.studentProfile.collectAsState()
    val scheduleToday by viewModel.scheduleToday.collectAsState()
    val scheduleTomorrow by viewModel.scheduleTomorrow.collectAsState()
    val homeworkList by viewModel.homeworkList.collectAsState()
    val meals by viewModel.mealsBalance.collectAsState()
    val dashboardDay by viewModel.dashboardDay.collectAsState()
    val isCompactSchedule by viewModel.isCompactSchedule.collectAsState()
    val hideExtraActivities by viewModel.hideExtraActivities.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val activeGpa by viewModel.activeGpa.collectAsState()
    val epguSyncError by viewModel.epguSyncError.collectAsState()
    val isCollegeRegion by viewModel.isCollegeRegion.collectAsState()
    val customClubs by viewModel.customClubs.collectAsState()

    val todayIso = remember { java.time.LocalDate.now().toString() }
    val tomorrowIso = remember { java.time.LocalDate.now().plusDays(1).toString() }

    val filteredToday = remember(scheduleToday, hideExtraActivities, customClubs, todayIso) {
        val base = if (hideExtraActivities) scheduleToday.filterNot { it.isExtraActivity } else scheduleToday
        ru.mesh.expressive.util.CollegeScheduleUtils.mergeScheduleWithCustomClubs(base, todayIso, customClubs)
    }
    val filteredTomorrow = remember(scheduleTomorrow, hideExtraActivities, customClubs, tomorrowIso) {
        val base = if (hideExtraActivities) scheduleTomorrow.filterNot { it.isExtraActivity } else scheduleTomorrow
        ru.mesh.expressive.util.CollegeScheduleUtils.mergeScheduleWithCustomClubs(base, tomorrowIso, customClubs)
    }

    DashboardContent(
        profile = profile,
        scheduleToday = filteredToday,
        scheduleTomorrow = filteredTomorrow,
        homeworkList = homeworkList,
        meals = meals,
        dashboardDay = dashboardDay,
        isCompactSchedule = isCompactSchedule,
        isRefreshing = isRefreshing,
        activeGpa = activeGpa,
        epguSyncError = epguSyncError,
        isCollegeRegion = isCollegeRegion,
        isLoggedIn = viewModel.isLoggedIn,
        onRefresh = { viewModel.refreshData() },
        onNavigate = onNavigate,
        onSelectDashboardDay = { viewModel.selectDashboardDay(it) },
        onOpenLessonDetails = { viewModel.openLessonDetails(it) },
        onOpenHomeworkDetails = { viewModel.openHomeworkDetails(it) },
        onToggleHomework = { viewModel.toggleHomework(it) },
        vacationsCard = {
            ru.mesh.expressive.ui.components.VacationsCard(viewModel = viewModel)
        }
    )
}

@Composable
fun DashboardContent(
    profile: StudentProfile,
    scheduleToday: List<LessonScheduleItem>,
    scheduleTomorrow: List<LessonScheduleItem>,
    homeworkList: List<HomeworkItem>,
    meals: MealsBalance,
    dashboardDay: DashboardDay,
    isCompactSchedule: Boolean,
    isRefreshing: Boolean,
    activeGpa: Double,
    epguSyncError: String? = null,
    isCollegeRegion: Boolean = false,
    isLoggedIn: Boolean,
    onRefresh: () -> Unit,
    onNavigate: (MainTab) -> Unit,
    onSelectDashboardDay: (DashboardDay) -> Unit,
    onOpenLessonDetails: (LessonScheduleItem) -> Unit,
    onOpenHomeworkDetails: (HomeworkItem) -> Unit,
    onToggleHomework: (String) -> Unit,
    vacationsCard: @Composable () -> Unit = {}
) {
    val nextSchoolDayInfo = remember { computeNextSchoolDayInfo() }
    val dayTitle = nextSchoolDayInfo.dayTitle

    val tomorrowAllHw = remember(homeworkList, nextSchoolDayInfo) {
        homeworkList.filter { it.matchesNextSchoolDay(nextSchoolDayInfo) }
    }
    val tomorrowPendingHw = remember(tomorrowAllHw) {
        tomorrowAllHw.filter { !it.isDone }
    }
    val allPendingHw = remember(homeworkList) {
        homeworkList.filter { !it.isDone }
    }

    val hasTomorrowSection = tomorrowAllHw.isNotEmpty()
    val sectionTitle = if (hasTomorrowSection) "Домашка $dayTitle" else "Ближайшие задания"
    val displayedHw = remember(hasTomorrowSection, tomorrowPendingHw, allPendingHw) {
        if (hasTomorrowSection) tomorrowPendingHw.take(3) else allPendingHw.take(3)
    }
    val totalInSectionPool = if (hasTomorrowSection) tomorrowPendingHw.size else allPendingHw.size
    val remainingCount = (totalInSectionPool - displayedHw.size).coerceAtLeast(0)

    val animatedGpa by animateFloatAsState(
        targetValue = activeGpa.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "animatedGpa"
    )
    val animatedBalance by animateFloatAsState(
        targetValue = meals.clientBalanceRub.toFloat(),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f),
        label = "animatedBalance"
    )

    val cardBorder = BorderStroke(
        width = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
    )

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
        ) {
            if (!epguSyncError.isNullOrBlank()) {
                item(key = "epgu_sync_error") {
                    Card(
                        modifier = Modifier.fillMaxWidth().animateItem(),
                        shape = ExpressiveCardShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = epguSyncError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onRefresh) {
                                Text("Повторить")
                            }
                        }
                    }
                }
            }

            if (!isLoggedIn) {
                item(key = "demo_banner") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .expressiveBounceClick { onNavigate(MainTab.AUTH) },
                        shape = ExpressiveCardShape,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Демонстрационный режим",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "Данные вымышлены. Нажмите для входа через mos.ru",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            item(key = "profile_header") {
                val heroGradient = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
                    )
                )
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .expressiveBounceClick { onNavigate(MainTab.SETTINGS) },
                    shape = ExpressiveHeroShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                ) 
