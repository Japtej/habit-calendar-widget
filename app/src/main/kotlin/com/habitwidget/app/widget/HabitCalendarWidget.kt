package com.habitwidget.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

class HabitCalendarWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override val previewSizeMode = SizeMode.Responsive(
        setOf(DpSize(280.dp, 220.dp), DpSize(340.dp, 300.dp))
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
            val weekOffset = repo.getWidgetWeekOffset(appWidgetId)
            val selectedHabitId = repo.getWidgetHabitId(appWidgetId)
            val today = LocalDate.now()

            GlanceTheme {
                if (habits.isEmpty()) {
                    EmptyHabitWidget()
                } else if (viewMode == WidgetViewMode.WEEK_MATRIX) {
                    WeekMatrixContent(
                        habits = habits,
                        weekOffset = weekOffset,
                        today = today,
                        interactive = true,
                    )
                } else {
                    val selectedHabit = selectedHabitId?.let { idToFind ->
                        habits.firstOrNull { it.id == idToFind }
                    }
                    UnifiedMonthCalendarContent(
                        habits = habits,
                        selectedHabit = selectedHabit,
                        displayMonth = displayMonth,
                        today = today,
                        interactive = true,
                    )
                }
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val today = LocalDate.now()
        val sampleHabits = listOf(
            Habit(
                id = "preview-water",
                name = "Drink Water",
                emoji = "💧",
                colorHex = 0xFF3B82F6,
                type = HabitType.BUILD,
                dailyTarget = 8,
                unit = "glasses",
                dailyLogs = mapOf(
                    today.minusDays(3).toString() to 8,
                    today.minusDays(2).toString() to 8,
                    today.minusDays(1).toString() to 8,
                    today.toString() to 5,
                ),
            ),
            Habit(
                id = "preview-workout",
                name = "Workout",
                emoji = "🏃",
                colorHex = 0xFF10B981,
                type = HabitType.BUILD,
                dailyTarget = 1,
                dailyLogs = mapOf(
                    today.minusDays(4).toString() to 1,
                    today.minusDays(2).toString() to 1,
                    today.minusDays(1).toString() to 1,
                    today.toString() to 1,
                ),
            ),
            Habit(
                id = "preview-avoid",
                name = "No Junk",
                emoji = "🍭",
                colorHex = 0xFF8B5CF6,
                type = HabitType.AVOID,
                dailyLogs = mapOf(
                    today.minusDays(2).toString() to -1,
                    today.minusDays(1).toString() to 1,
                    today.toString() to 1,
                ),
            ),
        )

        provideContent {
            GlanceTheme {
                WeekMatrixContent(
                    habits = sampleHabits,
                    weekOffset = 0,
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
        Text(text = "📅", style = TextStyle(fontSize = 28.sp))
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
 * VIEW 1: Unified Week Matrix (All Habits x 7 Days + Live Streaks).
 * Every cell is directly tappable on the home screen.
 */
@Composable
private fun WeekMatrixContent(
    habits: List<Habit>,
    weekOffset: Int,
    today: LocalDate,
    interactive: Boolean,
) {
    val endDay = today.plusWeeks(weekOffset.toLong())
    val weekDates = (6L downTo 0L).map { endDay.minusDays(it) }
    val startDay = weekDates.first()
    val rangeLabel = formatWeekRange(startDay, endDay)
    val todayMonth = YearMonth.from(today)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        // 1. Header: Month toggle | < Week Range > | + Add
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .height(28.dp)
                    .cornerRadius(14.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 9.dp)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<ToggleViewModeAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "📅 Month",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            // Week navigation
            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MiniCircleButton(
                    label = "‹",
                    size = 26.dp,
                    onClick = actionRunCallback<ShiftWeekAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to -1)
                    ),
                )
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .let { mod ->
                            if (interactive) {
                                mod.clickable(
                                    actionRunCallback<ShiftWeekAction>(
                                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 0)
                                    )
                                )
                            } else mod
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = rangeLabel,
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                if (weekOffset < 0 && interactive) {
                    MiniCircleButton(
                        label = "›",
                        size = 26.dp,
                        onClick = actionRunCallback<ShiftWeekAction>(
                            actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                        ),
                    )
                } else {
                    Box(modifier = GlanceModifier.size(26.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "›",
                            style = TextStyle(
                                color = ColorProvider(Color(0x44888888)),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Box(
                modifier = GlanceModifier
                    .size(28.dp)
                    .cornerRadius(14.dp)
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
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        // 2. Column Headers: Habit | 7 days | Streak (9 children <= 10 Glance limit)
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Habit",
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            for (date in weekDates) {
                val isToday = date == today
                Box(
                    modifier = GlanceModifier.width(26.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = shortDayLetter(date.dayOfWeek),
                        style = TextStyle(
                            color = if (isToday) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
            Box(
                modifier = GlanceModifier.width(30.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = "🔥",
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        // 3. Scrollable Habit Rows
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(habits, itemId = { it.id.hashCode().toLong() }) { habit ->
                val stats = StreakCalculator.calculateStats(habit, todayMonth, today)
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    WeekMatrixHabitRow(
                        habit = habit,
                        weekDates = weekDates,
                        streakDays = stats.currentStreak,
                        today = today,
                        interactive = interactive,
                    )
                    Spacer(modifier = GlanceModifier.height(5.dp))
                }
            }
        }
    }
}

@Composable
private fun WeekMatrixHabitRow(
    habit: Habit,
    weekDates: List<LocalDate>,
    streakDays: Int,
    today: LocalDate,
    interactive: Boolean,
) {
    val accentColor = Color(habit.colorHex)
    val accentProvider = ColorProvider(accentColor)
    val partialProvider = ColorProvider(accentColor.copy(alpha = 0.34f))
    val slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX))
    val whiteProvider = ColorProvider(Color.White)

    // 9 children total: Name + 7 day cells + Streak
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Habit label (tap opens this habit's Monthly Calendar)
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
                    style = TextStyle(fontSize = 14.sp),
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .size(8.dp)
                        .cornerRadius(4.dp)
                        .background(accentProvider),
                ) {}
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = habit.name,
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        // Middle: 7 tappable day circles
        for (date in weekDates) {
            val iso = date.toString()
            val status = habit.statusOn(iso)
            val count = habit.countOn(iso)
            val isToday = date == today

            val bg = when {
                status == DayStatus.COMPLETED -> accentProvider
                status == DayStatus.PARTIAL -> partialProvider
                status == DayStatus.SLIPPED -> slipProvider
                isToday -> GlanceTheme.colors.primaryContainer
                else -> GlanceTheme.colors.widgetBackground
            }
            val label = when (status) {
                DayStatus.COMPLETED -> "✓"
                DayStatus.PARTIAL -> count.toString()
                DayStatus.SLIPPED -> "×"
                DayStatus.EMPTY -> if (isToday) "+" else ""
            }
            val textColor = when {
                status == DayStatus.COMPLETED || status == DayStatus.SLIPPED -> whiteProvider
                status == DayStatus.PARTIAL -> GlanceTheme.colors.onSurface
                isToday -> GlanceTheme.colors.onPrimaryContainer
                else -> GlanceTheme.colors.onSurfaceVariant
            }

            Box(
                modifier = GlanceModifier.width(26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(22.dp)
                        .cornerRadius(11.dp)
                        .background(bg)
                        .let { mod ->
                            if (interactive) {
                                mod.clickable(
                                    actionRunCallback<ToggleDayAction>(
                                        actionParametersOf(
                                            HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                            HabitWidgetKeys.PARAM_DATE_ISO to iso,
                                        )
                                    )
                                )
                            } else mod
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (label.isNotEmpty()) {
                        Text(
                            text = label,
                            style = TextStyle(
                                color = textColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
            }
        }

        // Right: Streak
        Box(
            modifier = GlanceModifier.width(30.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = "${streakDays}d",
                maxLines = 1,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

/**
 * VIEW 2: Unified Monthly Calendar with Emoji Indicators + Clean Emoji Filter Dock.
 * - "All" mode shows completed habit emojis under every day of the month.
 * - Selecting a single habit icon switches to crisp full-color interactive day pills.
 */
@Composable
private fun UnifiedMonthCalendarContent(
    habits: List<Habit>,
    selectedHabit: Habit?,
    displayMonth: YearMonth,
    today: LocalDate,
    interactive: Boolean,
) {
    val size = LocalSize.current
    val isCompact = size.height < 210.dp
    val isLarge = size.height >= 280.dp
    val headerBtnSize = if (isCompact) 24.dp else 28.dp

    val monthTitle = "${
        displayMonth.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    } ${displayMonth.year}"

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(
                horizontal = if (isLarge) 12.dp else 10.dp,
                vertical = if (isCompact) 8.dp else 10.dp,
            ),
    ) {
        // 1. Header: Week toggle | < Month Year > | + Add
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = GlanceModifier
                    .height(headerBtnSize)
                    .cornerRadius(headerBtnSize / 2)
                    .background(GlanceTheme.colors.surfaceVariant)
                    .padding(horizontal = 9.dp)
                    .let { mod ->
                        if (interactive) mod.clickable(actionRunCallback<ToggleViewModeAction>())
                        else mod
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "▦ Week",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Row(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MiniCircleButton(
                    label = "‹",
                    size = 26.dp,
                    onClick = actionRunCallback<ShiftMonthAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to -1)
                    ),
                )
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
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
                MiniCircleButton(
                    label = "›",
                    size = 26.dp,
                    onClick = actionRunCallback<ShiftMonthAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.width(6.dp))

            Box(
                modifier = GlanceModifier
                    .size(headerBtnSize)
                    .cornerRadius(headerBtnSize / 2)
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
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // 2. Clean Compact Emoji Filter Dock (All + up to 6 circular emoji icon buttons)
        EmojiFilterDock(
            habits = habits,
            selectedHabit = selectedHabit,
            interactive = interactive,
        )

        // Optional compact stats bar when filtering to a single habit
        if (selectedHabit != null) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            val stats = StreakCalculator.calculateStats(selectedHabit, displayMonth, today)
            val accentColor = Color(selectedHabit.colorHex)
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${if (selectedHabit.emoji.isNotBlank()) "${selectedHabit.emoji} " else ""}${selectedHabit.name}",
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Spacer(modifier = GlanceModifier.width(4.dp))
                StatChip(text = "🔥 ${stats.currentStreak}d", isCompact = true)
                Spacer(modifier = GlanceModifier.width(4.dp))
                StatChip(text = "🏆 ${stats.bestStreak}d", isCompact = true)
                Spacer(modifier = GlanceModifier.width(4.dp))
                TodayActionControls(
                    habit = selectedHabit,
                    stats = stats,
                    today = today,
                    accentProvider = ColorProvider(accentColor),
                    partialProvider = ColorProvider(accentColor.copy(alpha = 0.30f)),
                    slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX)),
                    onAccentProvider = ColorProvider(Color.White),
                    interactive = interactive,
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(5.dp))

        // 3. Weekday Headers (S M T W T F S)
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
                            fontSize = if (isCompact) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))

        // 4. Monthly Grid
        if (selectedHabit == null) {
            // UNIFIED ALL-HABITS EMOJI CALENDAR
            val weeks = buildMonthDateMatrix(displayMonth)
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (week in weeks) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        for (date in week) {
                            UnifiedEmojiDayCell(
                                date = date,
                                habits = habits,
                                today = today,
                                isCompact = isCompact,
                                interactive = interactive,
                                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        } else {
            // SINGLE-HABIT INTERACTIVE CALENDAR
            val accentColor = Color(selectedHabit.colorHex)
            val weeks = CalendarMonthBuilder.buildMonthWeeks(displayMonth, selectedHabit, today)
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (week in weeks) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (cell in week) {
                            SingleHabitDaySlot(
                                cell = cell,
                                habitId = selectedHabit.id,
                                accentProvider = ColorProvider(accentColor),
                                partialProvider = ColorProvider(accentColor.copy(alpha = 0.30f)),
                                slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX)),
                                onAccentProvider = ColorProvider(Color.White),
                                isCompact = isCompact,
                                isLarge = isLarge,
                                interactive = interactive,
                                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Clean, single-row Emoji Filter Dock (no ugly scrollable text pills).
 * Max 8 children in Row: [All] + up to 6 habit icon chips + optional [›] cycle button.
 */
@Composable
private fun EmojiFilterDock(
    habits: List<Habit>,
    selectedHabit: Habit?,
    interactive: Boolean,
) {
    val visibleHabits = habits.take(6)
    val hasMore = habits.size > 6

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // "All" pill
        val allSelected = selectedHabit == null
        Box(
            modifier = GlanceModifier
                .height(26.dp)
                .cornerRadius(13.dp)
                .background(
                    if (allSelected) GlanceTheme.colors.primary
                    else GlanceTheme.colors.widgetBackground
                )
                .padding(horizontal = 10.dp)
                .let { mod ->
                    if (interactive) {
                        mod.clickable(
                            actionRunCallback<SetCalendarFilterAction>(
                                actionParametersOf(HabitWidgetKeys.PARAM_HABIT_ID to HabitRepository.FILTER_ALL)
                            )
                        )
                    } else mod
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "All",
                style = TextStyle(
                    color = if (allSelected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        for (habit in visibleHabits) {
            val isSelected = selectedHabit?.id == habit.id
            val accent = Color(habit.colorHex)
            Box(
                modifier = GlanceModifier.defaultWeight(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(26.dp)
                        .cornerRadius(13.dp)
                        .background(
                            if (isSelected) ColorProvider(accent)
                            else GlanceTheme.colors.widgetBackground
                        )
                        .let { mod ->
                            if (interactive) {
                                mod.clickable(
                                    actionRunCallback<SetCalendarFilterAction>(
                                        actionParametersOf(HabitWidgetKeys.PARAM_HABIT_ID to habit.id)
                                    )
                                )
                            } else mod
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val symbol = habit.emoji.ifBlank {
                        habit.name.firstOrNull()?.uppercase() ?: "•"
                    }
                    Text(
                        text = symbol,
                        style = TextStyle(
                            color = if (isSelected) ColorProvider(Color.White) else ColorProvider(accent),
                            fontSize = if (habit.emoji.isNotBlank()) 13.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        if (hasMore && interactive) {
            MiniCircleButton(
                label = "›",
                size = 24.dp,
                onClick = actionRunCallback<SwitchHabitAction>(
                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                ),
            )
        }
    }
}

@Composable
private fun UnifiedEmojiDayCell(
    date: LocalDate?,
    habits: List<Habit>,
    today: LocalDate,
    isCompact: Boolean,
    interactive: Boolean,
    modifier: GlanceModifier,
) {
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (date != null) {
            val iso = date.toString()
            val isToday = date == today
            val isFuture = date.isAfter(today)

            val markers = if (isFuture) {
                ""
            } else {
                buildString {
                    var count = 0
                    for (habit in habits) {
                        val st = habit.statusOn(iso)
                        if (st == DayStatus.COMPLETED) {
                            if (count < 6) {
                                append(habit.emoji.ifBlank { "•" })
                            }
                            count++
                        } else if (st == DayStatus.SLIPPED) {
                            if (count < 6) {
                                append("✕")
                            }
                            count++
                        }
                    }
                }
            }

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(8.dp)
                    .then(
                        if (isToday) GlanceModifier.background(GlanceTheme.colors.primaryContainer)
                        else GlanceModifier
                    )
                    .padding(top = 2.dp, start = 1.dp, end = 1.dp)
                    .let { mod ->
                        if (interactive && !isFuture) {
                            // Tapping any day in All-mode switches to Week Matrix to quickly check off habits
                            mod.clickable(actionRunCallback<ToggleViewModeAction>())
                        } else mod
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = date.dayOfMonth.toString(),
                    style = TextStyle(
                        color = when {
                            isToday -> GlanceTheme.colors.onPrimaryContainer
                            isFuture -> ColorProvider(Color(0x55888888))
                            else -> GlanceTheme.colors.onSurface
                        },
                        fontSize = if (isCompact) 10.sp else 11.sp,
                        fontWeight = if (isToday || markers.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                )
                if (markers.isNotEmpty()) {
                    Text(
                        text = markers,
                        maxLines = 2,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = if (isCompact) 7.sp else 8.sp,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun SingleHabitDaySlot(
    cell: CalendarDayCell?,
    habitId: String,
    accentProvider: ColorProvider,
    partialProvider: ColorProvider,
    slipProvider: ColorProvider,
    onAccentProvider: ColorProvider,
    isCompact: Boolean,
    isLarge: Boolean,
    interactive: Boolean,
    modifier: GlanceModifier,
) {
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cell != null) {
            val pillSize = when {
                isCompact -> 22.dp
                isLarge -> 32.dp
                else -> 26.dp
            }
            val dayFontSize = when {
                isCompact -> 11.sp
                isLarge -> 13.sp
                else -> 12.sp
            }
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
                cell.isFuture -> ColorProvider(Color(0x55888888))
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
                        fontSize = dayFontSize,
                        fontWeight = if (cell.status != DayStatus.EMPTY || cell.isToday) {
                            FontWeight.Bold
                        } else {
                            FontWeight.Medium
                        },
                        textAlign = TextAlign.Center,
                    ),
                )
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
                    .size(24.dp)
                    .cornerRadius(12.dp)
                    .background(GlanceTheme.colors.surfaceVariant)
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
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            Spacer(modifier = GlanceModifier.width(3.dp))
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
                .cornerRadius(11.dp)
                .background(todayBg)
                .padding(horizontal = 8.dp, vertical = 3.dp)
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
private fun StatChip(
    text: String,
    isCompact: Boolean = false,
) {
    Box(
        modifier = GlanceModifier
            .cornerRadius(10.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = if (isCompact) 6.dp else 8.dp, vertical = 3.dp),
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
    size: Dp = 26.dp,
    onClick: androidx.glance.action.Action,
) {
    Box(
        modifier = GlanceModifier
            .size(size)
            .cornerRadius(size / 2)
            .background(GlanceTheme.colors.surfaceVariant)
            .clickable(onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

private fun buildMonthDateMatrix(month: YearMonth): List<List<LocalDate?>> {
    val firstOfMonth = month.atDay(1)
    val leadingEmpty = when (firstOfMonth.dayOfWeek) {
        DayOfWeek.SUNDAY -> 0
        DayOfWeek.MONDAY -> 1
        DayOfWeek.TUESDAY -> 2
        DayOfWeek.WEDNESDAY -> 3
        DayOfWeek.THURSDAY -> 4
        DayOfWeek.FRIDAY -> 5
        DayOfWeek.SATURDAY -> 6
    }
    val cells = mutableListOf<LocalDate?>()
    repeat(leadingEmpty) { cells.add(null) }
    for (day in 1..month.lengthOfMonth()) {
        cells.add(month.atDay(day))
    }
    while (cells.size % 7 != 0) {
        cells.add(null)
    }
    return cells.chunked(7)
}

private fun shortDayLetter(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.SUNDAY -> "S"
    DayOfWeek.MONDAY -> "M"
    DayOfWeek.TUESDAY -> "T"
    DayOfWeek.WEDNESDAY -> "W"
    DayOfWeek.THURSDAY -> "T"
    DayOfWeek.FRIDAY -> "F"
    DayOfWeek.SATURDAY -> "S"
}

private fun formatWeekRange(start: LocalDate, end: LocalDate): String {
    val startMonth = start.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    val endMonth = end.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    return if (start.month == end.month) {
        "$startMonth ${start.dayOfMonth}–${end.dayOfMonth}"
    } else {
        "$startMonth ${start.dayOfMonth} – $endMonth ${end.dayOfMonth}"
    }
}
