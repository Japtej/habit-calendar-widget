package com.habitwidget.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.habitwidget.app.data.CalendarDayCell
import com.habitwidget.app.data.CalendarMonthBuilder
import com.habitwidget.app.data.DayStatus
import com.habitwidget.app.data.Habit
import com.habitwidget.app.data.HabitPresets
import com.habitwidget.app.data.HabitRepository
import com.habitwidget.app.data.HabitStats
import com.habitwidget.app.data.HabitType
import com.habitwidget.app.data.StreakCalculator
import com.habitwidget.app.data.WidgetViewMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

class HabitCalendarWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override val previewSizeMode: SizeMode = SizeMode.Responsive(
        setOf(DpSize(280.dp, 220.dp), DpSize(340.dp, 280.dp))
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val repo = HabitRepository(context)

        provideContent {
            // Read nonce so Glance recomposes whenever data is mutated
            @Suppress("UNUSED_VARIABLE")
            val nonce = currentState<Preferences>()[HabitWidgetKeys.REFRESH_NONCE] ?: 0L

            val habits = repo.getHabits()
            val viewMode = repo.getWidgetViewMode(appWidgetId)
            val displayMonth = repo.getWidgetDisplayMonth(appWidgetId)
            val today = LocalDate.now()

            GlanceTheme {
                if (habits.isEmpty()) {
                    EmptyHabitWidget()
                } else if (viewMode == WidgetViewMode.SUMMARY) {
                    val todayMonth = YearMonth.from(today)
                    val itemsWithStats = habits.map { habit ->
                        habit to StreakCalculator.calculateStats(habit, todayMonth, today)
                    }
                    UnifiedSummaryContent(
                        habitsWithStats = itemsWithStats,
                        today = today,
                        interactive = true,
                    )
                } else {
                    val selectedHabitId = repo.getWidgetHabitId(appWidgetId)
                    val habit = habits.firstOrNull { it.id == selectedHabitId } ?: habits.first()
                    val stats = StreakCalculator.calculateStats(
                        habit = habit,
                        displayMonth = displayMonth,
                        today = today,
                    )
                    val weeks = CalendarMonthBuilder.buildMonthWeeks(
                        month = displayMonth,
                        habit = habit,
                        today = today,
                    )
                    HabitCalendarContent(
                        habit = habit,
                        habitCount = habits.size,
                        stats = stats,
                        displayMonth = displayMonth,
                        weeks = weeks,
                        today = today,
                        interactive = true,
                    )
                }
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val today = LocalDate.now()
        val month = YearMonth.from(today)
        val water = Habit(
            id = "preview-water",
            name = "Drink Water",
            emoji = "💧",
            colorHex = 0xFF3B82F6,
            type = HabitType.BUILD,
            dailyTarget = 8,
            unit = "glasses",
            dailyLogs = mapOf(
                today.minusDays(2).toString() to 8,
                today.minusDays(1).toString() to 8,
                today.toString() to 5,
            ),
        )
        val workout = Habit(
            id = "preview-workout",
            name = "Workout",
            emoji = "🏃",
            colorHex = 0xFF10B981,
            type = HabitType.BUILD,
            dailyTarget = 1,
            dailyLogs = mapOf(
                today.minusDays(3).toString() to 1,
                today.minusDays(2).toString() to 1,
                today.minusDays(1).toString() to 1,
                today.toString() to 1,
            ),
        )
        val noJunk = Habit(
            id = "preview-avoid",
            name = "No Junk Food",
            emoji = "🍭",
            colorHex = 0xFF8B5CF6,
            type = HabitType.AVOID,
            dailyLogs = mapOf(
                today.minusDays(1).toString() to 1,
                today.toString() to 1,
            ),
        )
        val sampleList = listOf(water, workout, noJunk).map {
            it to StreakCalculator.calculateStats(it, month, today)
        }

        provideContent {
            GlanceTheme {
                UnifiedSummaryContent(
                    habitsWithStats = sampleList,
                    today = today,
                    interactive = false,
                )
            }
        }
    }
}

@Composable
private fun EmptyHabitWidget() {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(16.dp)
            .clickable(actionRunCallback<OpenHabitManagerAction>()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "🎯",
            style = TextStyle(fontSize = 28.sp),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        Text(
            text = "Tap to add your first habit",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

/**
 * Unified all-habits summary view: see & check off every habit at once without swiping.
 * Tapping any habit's name opens its full monthly calendar view.
 */
@Composable
private fun UnifiedSummaryContent(
    habitsWithStats: List<Pair<Habit, HabitStats>>,
    today: LocalDate,
    interactive: Boolean,
) {
    val completedTodayCount = habitsWithStats.count { (_, s) -> s.todayStatus == DayStatus.COMPLETED }
    val totalCount = habitsWithStats.size

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        // Header: Today Summary + Calendar View Toggle + Add Habit
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "Today's Habits",
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "$completedTodayCount of $totalCount done · Tap a habit for calendar",
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    ),
                )
            }

            // Switch to Monthly Calendar view
            Box(
                modifier = GlanceModifier
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<ToggleViewModeAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "📅 Cal",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // Add / Manage habits button
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .cornerRadius(13.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<OpenHabitManagerAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // Scrollable list of all habits
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(habitsWithStats, itemId = { (habit, _) -> habit.id.hashCode().toLong() }) { (habit, stats) ->
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    SummaryHabitRow(
                        habit = habit,
                        stats = stats,
                        today = today,
                        interactive = interactive,
                    )
                    Spacer(modifier = GlanceModifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun SummaryHabitRow(
    habit: Habit,
    stats: HabitStats,
    today: LocalDate,
    interactive: Boolean,
) {
    val accentColor = Color(habit.colorHex)
    val accentProvider = ColorProvider(accentColor)
    val partialProvider = ColorProvider(accentColor.copy(alpha = 0.28f))
    val slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX))
    val onAccentProvider = ColorProvider(Color.White)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(14.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left side: Emoji + Name + Streak (tapping opens this habit's Monthly Calendar)
        Row(
            modifier = GlanceModifier
                .defaultWeight()
                .let { mod ->
                    if (interactive) {
                        mod.clickable(
                            actionRunCallback<OpenHabitCalendarAction>(
                                actionParametersOf(HabitWidgetKeys.PARAM_HABIT_ID to habit.id)
                            )
                        )
                    } else mod
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (habit.emoji.isNotBlank()) {
                Text(
                    text = habit.emoji,
                    style = TextStyle(fontSize = 18.sp),
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .size(10.dp)
                        .cornerRadius(5.dp)
                        .background(accentProvider),
                ) {}
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = habit.name,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                val meta = buildString {
                    append("🔥 ${stats.currentStreak}d")
                    if (habit.type == HabitType.AVOID) {
                        append(" · Avoid")
                    } else if (habit.effectiveTarget > 1) {
                        val unitPart = if (habit.unit.isNotBlank()) " ${habit.unit}" else ""
                        append(" · ${habit.effectiveTarget}$unitPart/day")
                    }
                }
                Text(
                    text = meta,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 10.sp,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.width(6.dp))

        // Right side: Inline quick action buttons
        TodayActionControls(
            habit = habit,
            stats = stats,
            today = today,
            accentProvider = accentProvider,
            partialProvider = partialProvider,
            slipProvider = slipProvider,
            onAccentProvider = onAccentProvider,
            interactive = interactive,
        )
    }
}

@Composable
private fun HabitCalendarContent(
    habit: Habit,
    habitCount: Int,
    stats: HabitStats,
    displayMonth: YearMonth,
    weeks: List<List<CalendarDayCell?>>,
    today: LocalDate,
    interactive: Boolean,
) {
    val size = LocalSize.current
    val isCompact = size.height < 230.dp
    val accentColor = Color(habit.colorHex)
    val accentProvider = ColorProvider(accentColor)
    val partialProvider = ColorProvider(accentColor.copy(alpha = 0.30f))
    val slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX))
    val onAccentProvider = ColorProvider(Color.White)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = if (isCompact) 8.dp else 11.dp),
    ) {
        // 1. Header: Back to All Summary + Habit switcher + Habit title + Add button
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Back to Unified Summary button
            Box(
                modifier = GlanceModifier
                    .cornerRadius(11.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<ToggleViewModeAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "☰ All",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            if (habitCount > 1 && interactive) {
                MiniCircleButton(
                    label = "‹",
                    onClick = actionRunCallback<SwitchHabitAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to -1)
                    ),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
            }

            Row(
                modifier = GlanceModifier
                    .defaultWeight()
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<OpenHabitManagerAction>())
                        else mod
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val titleSuffix = when {
                    habit.type == HabitType.AVOID -> " (Avoid)"
                    habit.effectiveTarget > 1 && habit.unit.isNotBlank() ->
                        " · ${habit.effectiveTarget} ${habit.unit}"
                    habit.effectiveTarget > 1 -> " · ${habit.effectiveTarget}/day"
                    else -> ""
                }
                val emojiPrefix = if (habit.emoji.isNotBlank()) "${habit.emoji} " else ""
                Text(
                    text = "$emojiPrefix${habit.name}$titleSuffix",
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = if (isCompact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            if (habitCount > 1 && interactive) {
                Spacer(modifier = GlanceModifier.width(4.dp))
                MiniCircleButton(
                    label = "›",
                    onClick = actionRunCallback<SwitchHabitAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // Add / Manage habits button
            Box(
                modifier = GlanceModifier
                    .size(26.dp)
                    .cornerRadius(13.dp)
                    .background(GlanceTheme.colors.secondaryContainer)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<OpenHabitManagerAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSecondaryContainer,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 7.dp))

        // 2. Streaks & Quick Today Action Strip
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatChip(text = "🔥 ${stats.currentStreak}d")
            Spacer(modifier = GlanceModifier.width(4.dp))
            StatChip(text = "🏆 ${stats.bestStreak}d")
            Spacer(modifier = GlanceModifier.width(4.dp))
            StatChip(text = "${stats.completedInMonth}/${stats.totalDaysInMonth}")

            Spacer(modifier = GlanceModifier.defaultWeight())

            TodayActionControls(
                habit = habit,
                stats = stats,
                today = today,
                accentProvider = accentProvider,
                partialProvider = partialProvider,
                slipProvider = slipProvider,
                onAccentProvider = onAccentProvider,
                interactive = interactive,
            )
        }

        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 6.dp))

        // 3. Month Navigation Row
        val monthTitle = "${
            displayMonth.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
        } ${displayMonth.year}"

        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(11.dp)
                    .let { mod ->
                        if (interactive) {
                            mod.clickable(
                                actionRunCallback<ShiftMonthAction>(
                                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to -1)
                                )
                            )
                        } else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "‹",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .let { mod ->
                        if (interactive) {
                            mod.clickable(
                                actionRunCallback<ShiftMonthAction>(
                                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 0)
                                )
                            )
                        } else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = monthTitle,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(11.dp)
                    .let { mod ->
                        if (interactive) {
                            mod.clickable(
                                actionRunCallback<ShiftMonthAction>(
                                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                                )
                            )
                        } else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "›",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))

        // 4. Weekday Headers (S M T W T F S)
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            for (dayLabel in CalendarMonthBuilder.weekdayHeaders) {
                Box(
                    modifier = GlanceModifier.defaultWeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = dayLabel,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))

        // 5. Calendar Month Grid (5 or 6 rows x 7 columns)
        Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            for (week in weeks) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    for (cell in week) {
                        CalendarDaySlot(
                            cell = cell,
                            habitId = habit.id,
                            accentProvider = accentProvider,
                            partialProvider = partialProvider,
                            slipProvider = slipProvider,
                            onAccentProvider = onAccentProvider,
                            isCompact = isCompact,
                            interactive = interactive,
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayActionControls(
    habit: Habit,
    stats: HabitStats,
    today: LocalDate,
    accentProvider: ColorProvider,
    partialProvider: ColorProvider,
    slipProvider: ColorProvider,
    onAccentProvider: ColorProvider,
    interactive: Boolean,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (habit.type == HabitType.BUILD && habit.effectiveTarget > 1 && stats.todayCount > 0 && interactive) {
            Box(
                modifier = GlanceModifier
                    .size(22.dp)
                    .cornerRadius(11.dp)
                    .background(GlanceTheme.colors.widgetBackground)
                    .clickable(
                        actionRunCallback<DecrementDayAction>(
                            actionParametersOf(
                                HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                HabitWidgetKeys.PARAM_DATE_ISO to today.toString(),
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "−",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
        }

        val todayBg = when (stats.todayStatus) {
            DayStatus.COMPLETED -> accentProvider
            DayStatus.PARTIAL -> partialProvider
            DayStatus.SLIPPED -> slipProvider
            DayStatus.EMPTY -> GlanceTheme.colors.primaryContainer
        }
        val todayTextColor = when (stats.todayStatus) {
            DayStatus.COMPLETED, DayStatus.SLIPPED -> onAccentProvider
            DayStatus.PARTIAL -> GlanceTheme.colors.onSurface
            DayStatus.EMPTY -> GlanceTheme.colors.onPrimaryContainer
        }
        val todayLabel = when (habit.type) {
            HabitType.AVOID -> when (stats.todayStatus) {
                DayStatus.COMPLETED -> "✓ Clean"
                DayStatus.SLIPPED -> "✕ Slipped"
                else -> "+ Clean?"
            }
            HabitType.BUILD -> if (habit.effectiveTarget > 1) {
                if (stats.todayStatus == DayStatus.COMPLETED) {
                    "✓ ${stats.todayCount}/${stats.dailyTarget}"
                } else {
                    "+1 (${stats.todayCount}/${stats.dailyTarget})"
                }
            } else {
                if (stats.todayStatus == DayStatus.COMPLETED) "✓ Done" else "+ Done"
            }
        }

        Box(
            modifier = GlanceModifier
                .cornerRadius(12.dp)
                .background(todayBg)
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .let { mod ->
                    if (interactive) {
                        mod.clickable(
                            actionRunCallback<ToggleDayAction>(
                                actionParametersOf(
                                    HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                    HabitWidgetKeys.PARAM_DATE_ISO to today.toString(),
                                )
                            )
                        )
                    } else mod
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = todayLabel,
                style = TextStyle(
                    color = todayTextColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun CalendarDaySlot(
    cell: CalendarDayCell?,
    habitId: String,
    accentProvider: ColorProvider,
    partialProvider: ColorProvider,
    slipProvider: ColorProvider,
    onAccentProvider: ColorProvider,
    isCompact: Boolean,
    interactive: Boolean,
    modifier: GlanceModifier,
) {
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cell != null) {
            val pillSize = if (isCompact) 20.dp else 25.dp
            val bgModifier = when {
                cell.status == DayStatus.COMPLETED -> GlanceModifier.background(accentProvider)
                cell.status == DayStatus.PARTIAL -> GlanceModifier.background(partialProvider)
                cell.status == DayStatus.SLIPPED -> GlanceModifier.background(slipProvider)
                cell.isToday -> GlanceModifier.background(GlanceTheme.colors.primaryContainer)
                else -> GlanceModifier
            }
            val textColor = when {
                cell.status == DayStatus.COMPLETED || cell.status == DayStatus.SLIPPED -> onAccentProvider
                cell.status == DayStatus.PARTIAL -> GlanceTheme.colors.onSurface
                cell.isToday -> GlanceTheme.colors.onPrimaryContainer
                cell.isFuture -> ColorProvider(Color(0x66888888))
                else -> GlanceTheme.colors.onSurface
            }
            val clickModifier = if (interactive && !cell.isFuture) {
                GlanceModifier.clickable(
                    actionRunCallback<ToggleDayAction>(
                        actionParametersOf(
                            HabitWidgetKeys.PARAM_HABIT_ID to habitId,
                            HabitWidgetKeys.PARAM_DATE_ISO to cell.date.toString(),
                        )
                    )
                )
            } else {
                GlanceModifier
            }

            Box(
                modifier = GlanceModifier
                    .size(pillSize)
                    .cornerRadius(pillSize / 2)
                    .then(bgModifier)
                    .then(clickModifier),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cell.dayOfMonth.toString(),
                    style = TextStyle(
                        color = textColor,
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = if (cell.status != DayStatus.EMPTY || cell.isToday) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Normal
                        },
                        textAlign = TextAlign.Center,
                    ),
                )
            }
        }
    }
}

@Composable
private fun StatChip(text: String) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(10.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            ),
        )
    }
}

@Composable
private fun MiniCircleButton(
    label: String,
    onClick: androidx.glance.action.Action,
) {
    Box(
        modifier = GlanceModifier
            .size(22.dp)
            .cornerRadius(11.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .clickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}
