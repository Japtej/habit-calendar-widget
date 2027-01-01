package com.habitwidget.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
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
import com.habitwidget.app.data.CalendarMarkerStyle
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

/**
 * Computed visual metrics derived from LocalSize.current so every element
 * (header, tiles, calendar cells, week matrix) rescales smoothly when resized.
 */
private data class WidgetMetrics(
    val width: Dp,
    val height: Dp,
    val outerPadH: Dp,
    val outerPadV: Dp,
    val headerHeight: Dp,
    val tabFontSize: TextUnit,
    val tabPadH: Dp,
    val isCompactHeight: Boolean,
    val isNarrowWidth: Boolean,
)

private fun computeMetrics(size: DpSize): WidgetMetrics {
    val w = size.width
    val h = size.height
    val isCompactH = h < 200.dp
    val isLargeH = h >= 280.dp
    val isNarrowW = w < 280.dp

    return WidgetMetrics(
        width = w,
        height = h,
        outerPadH = if (isNarrowW) 8.dp else if (w >= 340.dp) 12.dp else 10.dp,
        outerPadV = if (isCompactH) 7.dp else if (isLargeH) 11.dp else 9.dp,
        headerHeight = if (isCompactH) 24.dp else if (isLargeH) 28.dp else 26.dp,
        tabFontSize = if (isCompactH || isNarrowW) 10.sp else 11.sp,
        tabPadH = if (isNarrowW) 7.dp else 10.dp,
        isCompactHeight = isCompactH,
        isNarrowWidth = isNarrowW,
    )
}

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
            val markerStyle = repo.getCalendarMarkerStyle()
            val today = LocalDate.now()
            val metrics = computeMetrics(LocalSize.current)

            GlanceTheme {
                if (habits.isEmpty()) {
                    EmptyHabitWidget()
                } else {
                    when (viewMode) {
                        WidgetViewMode.TODAY_TILES -> TodayTilesContent(
                            habits = habits,
                            today = today,
                            metrics = metrics,
                            interactive = true,
                        )
                        WidgetViewMode.WEEK_MATRIX -> WeekMatrixContent(
                            habits = habits,
                            weekOffset = weekOffset,
                            today = today,
                            metrics = metrics,
                            interactive = true,
                        )
                        WidgetViewMode.MONTH_CALENDAR -> {
                            val selectedHabit = selectedHabitId?.let { idToFind ->
                                habits.firstOrNull { it.id == idToFind }
                            }
                            UnifiedMonthCalendarContent(
                                habits = habits,
                                selectedHabit = selectedHabit,
                                displayMonth = displayMonth,
                                markerStyle = markerStyle,
                                today = today,
                                metrics = metrics,
                                interactive = true,
                            )
                        }
                    }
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
                colorHex = 0xFF2563EB,
                type = HabitType.BUILD,
                dailyTarget = 8,
                unit = "glasses",
                dailyLogs = mapOf(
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
                    today.minusDays(1).toString() to 1,
                    today.toString() to 1,
                ),
            ),
            Habit(
                id = "preview-avoid",
                name = "No Junk",
                emoji = "🍭",
                colorHex = 0xFF7C3AED,
                type = HabitType.AVOID,
                createdDate = today.minusDays(3).toString(),
            ),
            Habit(
                id = "preview-read",
                name = "Read 20m",
                emoji = "📚",
                colorHex = 0xFFF97316,
                type = HabitType.BUILD,
                dailyTarget = 1,
            ),
        )

        provideContent {
            val metrics = computeMetrics(LocalSize.current)
            GlanceTheme {
                TodayTilesContent(
                    habits = sampleHabits,
                    today = today,
                    metrics = metrics,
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
 * Shared 3-tab widget header that scales cleanly with WidgetMetrics.
 */
@Composable
private fun WidgetModeHeader(
    activeMode: WidgetViewMode,
    metrics: WidgetMetrics,
    rightSummary: String? = null,
    interactive: Boolean,
) {
    val h = metrics.headerHeight
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .cornerRadius((h + 4.dp) / 2)
                .background(GlanceTheme.colors.surfaceVariant)
                .padding(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeTabPill(
                label = "Today",
                selected = activeMode == WidgetViewMode.TODAY_TILES,
                targetMode = WidgetViewMode.TODAY_TILES,
                metrics = metrics,
                interactive = interactive,
            )
            ModeTabPill(
                label = "Week",
                selected = activeMode == WidgetViewMode.WEEK_MATRIX,
                targetMode = WidgetViewMode.WEEK_MATRIX,
                metrics = metrics,
                interactive = interactive,
            )
            ModeTabPill(
                label = "Month",
                selected = activeMode == WidgetViewMode.MONTH_CALENDAR,
                targetMode = WidgetViewMode.MONTH_CALENDAR,
                metrics = metrics,
                interactive = interactive,
            )
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        if (rightSummary != null) {
            Text(
                text = rightSummary,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = if (metrics.isCompactHeight) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.width(5.dp))
        }

        Box(
            modifier = GlanceModifier
                .size(h)
                .cornerRadius(h / 2)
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
                    fontSize = if (metrics.isCompactHeight) 15.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun ModeTabPill(
    label: String,
    selected: Boolean,
    targetMode: WidgetViewMode,
    metrics: WidgetMetrics,
    interactive: Boolean,
) {
    val h = metrics.headerHeight - 2.dp
    Box(
        modifier = GlanceModifier
            .height(h)
            .cornerRadius(h / 2)
            .then(
                if (selected) GlanceModifier.background(GlanceTheme.colors.primary)
                else GlanceModifier
            )
            .padding(horizontal = metrics.tabPadH)
            .let { mod ->
                if (interactive && !selected) {
                    mod.clickable(
                        actionRunCallback<SetViewModeAction>(
                            actionParametersOf(HabitWidgetKeys.PARAM_VIEW_MODE to targetMode.name)
                        )
                    )
                } else mod
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = if (selected) GlanceTheme.colors.onPrimary else GlanceTheme.colors.onSurfaceVariant,
                fontSize = metrics.tabFontSize,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

/**
 * VIEW 1: Fluidly Rescaling Today Dashboard.
 *
 * Automatically computes optimal columns (2, 3, or 4) and exact per-tile height from
 * LocalSize.current so every habit fills the widget cleanly with ZERO half-cut rows:
 * - Up to 5 rows (<=15 habits) render in a weight-distributed Column so resizing the
 *   widget vertically or horizontally immediately rescales every tile!
 * - Only falls back to LazyColumn when cellHeight would drop below 40dp (e.g., 16+ habits
 *   or a very short 1-row widget).
 */
@Composable
private fun TodayTilesContent(
    habits: List<Habit>,
    today: LocalDate,
    metrics: WidgetMetrics,
    interactive: Boolean,
) {
    val todayIso = today.toString()
    val todayMonth = YearMonth.from(today)
    val doneCount = habits.count { it.statusOn(todayIso, today) == DayStatus.COMPLETED }

    // Choose column count from BOTH habit count and widget width
    val columns = when {
        habits.size <= 4 -> 2
        habits.size <= 6 -> if (metrics.height < 210.dp && metrics.width >= 300.dp) 3 else 2
        habits.size <= 12 -> 3
        metrics.width >= 320.dp -> 4
        else -> 3
    }

    val rows = habits.chunked(columns)
    val rowGap = if (rows.size >= 4 || metrics.isCompactHeight) 4.dp else 6.dp
    val colGap = if (columns >= 3) 5.dp else 7.dp
    val headerGap = if (metrics.isCompactHeight) 5.dp else 7.dp

    val availableHeight = (metrics.height - metrics.outerPadV * 2 - metrics.headerHeight - headerGap - 4.dp)
        .coerceAtLeast(60.dp)
    val totalRowGaps = rowGap * (rows.size - 1).coerceAtLeast(0)
    val cellHeight = (availableHeight - totalRowGaps) / rows.size.coerceAtLeast(1)

    // Use weight-distributed fluid grid whenever rows <= 5 and tiles have >= 40dp each
    val useFluidGrid = rows.size <= 5 && cellHeight >= 40.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = metrics.outerPadH, vertical = metrics.outerPadV),
    ) {
        WidgetModeHeader(
            activeMode = WidgetViewMode.TODAY_TILES,
            metrics = metrics,
            rightSummary = "$doneCount/${habits.size}",
            interactive = interactive,
        )

        Spacer(modifier = GlanceModifier.height(headerGap))

        if (useFluidGrid) {
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (rowIndex in rows.indices) {
                    if (rowIndex > 0) Spacer(modifier = GlanceModifier.height(rowGap))
                    val rowHabits = rows[rowIndex]
                    Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                        for (col in 0 until columns) {
                            if (col > 0) Spacer(modifier = GlanceModifier.width(colGap))
                            val habit = rowHabits.getOrNull(col)
                            if (habit != null) {
                                val stats = StreakCalculator.calculateStats(habit, todayMonth, today)
                                TodayHabitTile(
                                    habit = habit,
                                    stats = stats,
                                    todayIso = todayIso,
                                    columns = columns,
                                    cellHeight = cellHeight,
                                    interactive = interactive,
                                    modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                                )
                            } else {
                                Spacer(modifier = GlanceModifier.defaultWeight().fillMaxHeight())
                            }
                        }
                    }
                }
            }
        } else {
            // Overflow fallback for 16+ habits or tiny 4x1 strip
            LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
                items(rows.indices.toList(), itemId = { it.toLong() }) { rowIndex ->
                    val rowHabits = rows[rowIndex]
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(modifier = GlanceModifier.fillMaxWidth()) {
                            for (col in 0 until columns) {
                                if (col > 0) Spacer(modifier = GlanceModifier.width(colGap))
                                val habit = rowHabits.getOrNull(col)
                                if (habit != null) {
                                    val stats = StreakCalculator.calculateStats(habit, todayMonth, today)
                                    TodayHabitTile(
                                        habit = habit,
                                        stats = stats,
                                        todayIso = todayIso,
                                        columns = columns,
                                        cellHeight = 52.dp,
                                        interactive = interactive,
                                        modifier = GlanceModifier.defaultWeight(),
                                    )
                                } else {
                                    Spacer(modifier = GlanceModifier.defaultWeight())
                                }
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(rowGap))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHabitTile(
    habit: Habit,
    stats: HabitStats,
    todayIso: String,
    columns: Int,
    cellHeight: Dp,
    interactive: Boolean,
    modifier: GlanceModifier,
) {
    val accent = Color(habit.colorHex)
    val slipColor = Color(HabitPresets.SLIP_COLOR_HEX)
    val isFilled = stats.todayStatus == DayStatus.COMPLETED || stats.todayStatus == DayStatus.SLIPPED

    val bg = when (stats.todayStatus) {
        DayStatus.COMPLETED -> ColorProvider(accent)
        DayStatus.PARTIAL -> ColorProvider(accent.copy(alpha = 0.28f))
        DayStatus.SLIPPED -> ColorProvider(slipColor)
        DayStatus.EMPTY -> GlanceTheme.colors.surfaceVariant
    }
    val primaryText = if (isFilled) ColorProvider(Color.White) else GlanceTheme.colors.onSurface
    val secondaryText = if (isFilled) ColorProvider(Color(0xDDFFFFFF)) else GlanceTheme.colors.onSurfaceVariant
    val pillBg = if (isFilled) ColorProvider(Color(0x33FFFFFF)) else GlanceTheme.colors.widgetBackground

    val badgeText = when (habit.type) {
        HabitType.AVOID -> when (stats.todayStatus) {
            DayStatus.COMPLETED -> "✓ Clean"
            DayStatus.SLIPPED -> "✕ Slip"
            else -> "+ Clean"
        }
        HabitType.BUILD -> if (habit.effectiveTarget > 1) {
            if (stats.todayStatus == DayStatus.COMPLETED) "✓ ${stats.todayCount}/${stats.dailyTarget}"
            else "${stats.todayCount}/${stats.dailyTarget}"
        } else {
            if (stats.todayStatus == DayStatus.COMPLETED) "✓ Done" else "Tap"
        }
    }

    // 3 visual density tiers driven by exact available cellHeight
    val isCompactTile = cellHeight < 66.dp
    val isSpaciousTile = cellHeight >= 86.dp

    val corner = when {
        isCompactTile -> 12.dp
        columns >= 3 -> 14.dp
        else -> 16.dp
    }
    val padH = when {
        columns >= 4 -> 6.dp
        isCompactTile -> 7.dp
        columns == 3 -> 8.dp
        else -> 11.dp
    }
    val padV = when {
        cellHeight < 50.dp -> 4.dp
        isCompactTile -> 6.dp
        isSpaciousTile -> 10.dp
        else -> 7.dp
    }
    val titleSize = when {
        columns >= 4 -> 10.sp
        isCompactTile -> 11.sp
        isSpaciousTile -> 14.sp
        columns == 3 -> 12.sp
        else -> 13.sp
    }
    val badgeSize = when {
        isCompactTile || columns >= 4 -> 10.sp
        isSpaciousTile -> 12.sp
        else -> 11.sp
    }
    val emojiSize = when {
        isCompactTile -> 13.sp
        isSpaciousTile -> 19.sp
        columns >= 3 -> 15.sp
        else -> 17.sp
    }

    Column(
        modifier = modifier
            .cornerRadius(corner)
            .background(bg)
            .padding(horizontal = padH, vertical = padV)
            .let { mod ->
                if (interactive) {
                    mod.clickable(
                        actionRunCallback<ToggleDayAction>(
                            actionParametersOf(
                                HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                HabitWidgetKeys.PARAM_DATE_ISO to todayIso,
                            )
                        )
                    )
                } else mod
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isCompactTile) {
            // COMPACT 2-LINE LAYOUT: fits 40..65dp cleanly with zero vertical clipping
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (habit.emoji.isNotBlank()) {
                    Text(text = habit.emoji, style = TextStyle(fontSize = emojiSize))
                } else {
                    Box(
                        modifier = GlanceModifier
                            .size(8.dp)
                            .cornerRadius(4.dp)
                            .background(if (isFilled) ColorProvider(Color.White) else ColorProvider(accent)),
                    ) {}
                }
                Spacer(modifier = GlanceModifier.width(4.dp))
                Text(
                    text = habit.name,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(
                        color = primaryText,
                        fontSize = titleSize,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.height(if (cellHeight < 50.dp) 2.dp else 4.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(7.dp)
                        .background(pillBg)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        style = TextStyle(
                            color = primaryText,
                            fontSize = badgeSize,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                if (habit.type == HabitType.BUILD && habit.effectiveTarget > 1 && stats.todayCount > 0 && interactive) {
                    Box(
                        modifier = GlanceModifier
                            .size(18.dp)
                            .cornerRadius(9.dp)
                            .background(pillBg)
                            .clickable(
                                actionRunCallback<DecrementDayAction>(
                                    actionParametersOf(
                                        HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                        HabitWidgetKeys.PARAM_DATE_ISO to todayIso,
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "−",
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                } else if (columns <= 3) {
                    Text(
                        text = "🔥${stats.currentStreak}d",
                        maxLines = 1,
                        style = TextStyle(
                            color = secondaryText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        } else {
            // STANDARD / SPACIOUS 3-LINE LAYOUT (>= 66dp tall)
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (habit.emoji.isNotBlank()) {
                    Text(text = habit.emoji, style = TextStyle(fontSize = emojiSize))
                } else {
                    Box(
                        modifier = GlanceModifier
                            .size(10.dp)
                            .cornerRadius(5.dp)
                            .background(if (isFilled) ColorProvider(Color.White) else ColorProvider(accent)),
                    ) {}
                }
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "🔥${stats.currentStreak}d",
                    maxLines = 1,
                    style = TextStyle(
                        color = secondaryText,
                        fontSize = if (isSpaciousTile) 12.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }

            Spacer(modifier = GlanceModifier.height(if (isSpaciousTile) 6.dp else 3.dp))

            Text(
                text = habit.name,
                maxLines = 1,
                style = TextStyle(
                    color = primaryText,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                ),
            )

            Spacer(modifier = GlanceModifier.height(if (isSpaciousTile) 6.dp else 4.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(8.dp)
                        .background(pillBg)
                        .padding(horizontal = if (isSpaciousTile) 9.dp else 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        maxLines = 1,
                        style = TextStyle(
                            color = primaryText,
                            fontSize = badgeSize,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                if (habit.type == HabitType.BUILD && habit.effectiveTarget > 1 && stats.todayCount > 0 && interactive) {
                    val undoSize = if (isSpaciousTile) 22.dp else 20.dp
                    Box(
                        modifier = GlanceModifier
                            .size(undoSize)
                            .cornerRadius(undoSize / 2)
                            .background(pillBg)
                            .clickable(
                                actionRunCallback<DecrementDayAction>(
                                    actionParametersOf(
                                        HabitWidgetKeys.PARAM_HABIT_ID to habit.id,
                                        HabitWidgetKeys.PARAM_DATE_ISO to todayIso,
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "−",
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/**
 * VIEW 2: Unified Week Matrix (All Habits x 7 Days + Live Streaks).
 * Scales day-column width and circle size cleanly to the widget's width.
 */
@Composable
private fun WeekMatrixContent(
    habits: List<Habit>,
    weekOffset: Int,
    today: LocalDate,
    metrics: WidgetMetrics,
    interactive: Boolean,
) {
    val endDay = today.plusWeeks(weekOffset.toLong())
    val weekDates = (6L downTo 0L).map { endDay.minusDays(it) }
    val rangeLabel = formatWeekRange(weekDates.first(), endDay)
    val todayMonth = YearMonth.from(today)

    val dayColWidth = when {
        metrics.width < 280.dp -> 22.dp
        metrics.width >= 340.dp -> 28.dp
        else -> 25.dp
    }
    val circleSize = dayColWidth - 4.dp
    val streakColWidth = if (metrics.isNarrowWidth) 26.dp else 30.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = metrics.outerPadH, vertical = metrics.outerPadV),
    ) {
        WidgetModeHeader(
            activeMode = WidgetViewMode.WEEK_MATRIX,
            metrics = metrics,
            interactive = interactive,
        )

        Spacer(modifier = GlanceModifier.height(if (metrics.isCompactHeight) 4.dp else 6.dp))

        // Compact Week Navigation bar
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniCircleButton(
                label = "‹",
                size = 24.dp,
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            if (weekOffset < 0 && interactive) {
                MiniCircleButton(
                    label = "›",
                    size = 24.dp,
                    onClick = actionRunCallback<ShiftWeekAction>(
                        actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                    ),
                )
            } else {
                Box(modifier = GlanceModifier.size(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "›",
                        style = TextStyle(
                            color = ColorProvider(Color(0x44888888)),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(4.dp))

        // Column Headers
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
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
                    modifier = GlanceModifier.width(dayColWidth),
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
                modifier = GlanceModifier.width(streakColWidth),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(text = "🔥", style = TextStyle(fontSize = 11.sp))
            }
        }

        Spacer(modifier = GlanceModifier.height(3.dp))

        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(habits, itemId = { it.id.hashCode().toLong() }) { habit ->
                val stats = StreakCalculator.calculateStats(habit, todayMonth, today)
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    WeekMatrixHabitRow(
                        habit = habit,
                        weekDates = weekDates,
                        streakDays = stats.currentStreak,
                        today = today,
                        dayColWidth = dayColWidth,
                        circleSize = circleSize,
                        streakColWidth = streakColWidth,
                        interactive = interactive,
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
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
    dayColWidth: Dp,
    circleSize: Dp,
    streakColWidth: Dp,
    interactive: Boolean,
) {
    val accentColor = Color(habit.colorHex)
    val accentProvider = ColorProvider(accentColor)
    val partialProvider = ColorProvider(accentColor.copy(alpha = 0.34f))
    val slipProvider = ColorProvider(Color(HabitPresets.SLIP_COLOR_HEX))
    val whiteProvider = ColorProvider(Color.White)

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(12.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
                Text(text = habit.emoji, style = TextStyle(fontSize = 13.sp))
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

        for (date in weekDates) {
            val iso = date.toString()
            val status = habit.statusOn(iso, today)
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
                modifier = GlanceModifier.width(dayColWidth),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(circleSize)
                        .cornerRadius(circleSize / 2)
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
                                fontSize = if (circleSize < 20.dp) 10.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            ),
                        )
                    }
                }
            }
        }

        Box(
            modifier = GlanceModifier.width(streakColWidth),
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
 * VIEW 3: Unified Monthly Calendar (Color Dots OR Emojis) + Emoji Filter Dock.
 * Rescales day cells, dots, and emojis dynamically from available cell dimensions.
 */
@Composable
private fun UnifiedMonthCalendarContent(
    habits: List<Habit>,
    selectedHabit: Habit?,
    displayMonth: YearMonth,
    markerStyle: CalendarMarkerStyle,
    today: LocalDate,
    metrics: WidgetMetrics,
    interactive: Boolean,
) {
    val monthTitle = "${
        displayMonth.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())
    } ${displayMonth.year}"

    val dateWeeks = buildMonthDateMatrix(displayMonth)
    val availableCalHeight = (metrics.height - metrics.outerPadV * 2 - metrics.headerHeight - 78.dp)
        .coerceAtLeast(100.dp)
    val cellHeight = availableCalHeight / dateWeeks.size.coerceAtLeast(5)
    val cellWidth = ((metrics.width - metrics.outerPadH * 2) / 7).coerceAtLeast(24.dp)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(24.dp)
            .padding(horizontal = metrics.outerPadH, vertical = metrics.outerPadV),
    ) {
        WidgetModeHeader(
            activeMode = WidgetViewMode.MONTH_CALENDAR,
            metrics = metrics,
            interactive = interactive,
        )

        Spacer(modifier = GlanceModifier.height(if (metrics.isCompactHeight) 4.dp else 5.dp))

        EmojiFilterDock(
            habits = habits,
            selectedHabit = selectedHabit,
            metrics = metrics,
            interactive = interactive,
        )

        Spacer(modifier = GlanceModifier.height(4.dp))

        // Month Navigation Row
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiniCircleButton(
                label = "‹",
                size = 24.dp,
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
                val centerLabel = if (selectedHabit != null) {
                    val stats = StreakCalculator.calculateStats(selectedHabit, displayMonth, today)
                    "$monthTitle · 🔥${stats.currentStreak}d"
                } else {
                    monthTitle
                }
                Text(
                    text = centerLabel,
                    maxLines = 1,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = if (metrics.isCompactHeight) 11.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            MiniCircleButton(
                label = "›",
                size = 24.dp,
                onClick = actionRunCallback<ShiftMonthAction>(
                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                ),
            )
        }

        Spacer(modifier = GlanceModifier.height(3.dp))

        // Weekday Headers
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
                            fontSize = if (metrics.isCompactHeight) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(2.dp))

        if (selectedHabit == null) {
            Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                for (week in dateWeeks) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        for (date in week) {
                            UnifiedMonthDayCell(
                                date = date,
                                habits = habits,
                                markerStyle = markerStyle,
                                today = today,
                                cellHeight = cellHeight,
                                interactive = interactive,
                                modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                            )
                        }
                    }
                }
            }
        } else {
            val accentColor = Color(selectedHabit.colorHex)
            val weeks = CalendarMonthBuilder.buildMonthWeeks(displayMonth, selectedHabit, today)
            val pillSize = minOf(cellWidth - 4.dp, cellHeight - 2.dp).coerceIn(20.dp, 34.dp)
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
                                pillSize = pillSize,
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

@Composable
private fun EmojiFilterDock(
    habits: List<Habit>,
    selectedHabit: Habit?,
    metrics: WidgetMetrics,
    interactive: Boolean,
) {
    val maxIcons = if (metrics.isNarrowWidth) 5 else 6
    val visibleHabits = habits.take(maxIcons)
    val hasMore = habits.size > maxIcons
    val chipSize = if (metrics.isCompactHeight) 22.dp else 24.dp

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .cornerRadius(15.dp)
            .background(GlanceTheme.colors.surfaceVariant)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val allSelected = selectedHabit == null
        Box(
            modifier = GlanceModifier
                .height(chipSize)
                .cornerRadius(chipSize / 2)
                .background(
                    if (allSelected) GlanceTheme.colors.primary
                    else GlanceTheme.colors.widgetBackground
                )
                .padding(horizontal = 9.dp)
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
                        .size(chipSize)
                        .cornerRadius(chipSize / 2)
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
                            fontSize = if (habit.emoji.isNotBlank()) 12.sp else 11.sp,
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
                size = chipSize - 2.dp,
                onClick = actionRunCallback<SwitchHabitAction>(
                    actionParametersOf(HabitWidgetKeys.PARAM_DELTA to 1)
                ),
            )
        }
    }
}

@Composable
private fun UnifiedMonthDayCell(
    date: LocalDate?,
    habits: List<Habit>,
    markerStyle: CalendarMarkerStyle,
    today: LocalDate,
    cellHeight: Dp,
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
            val isTinyCell = cellHeight < 28.dp
            val dotSize = if (isTinyCell) 4.dp else if (cellHeight >= 38.dp) 6.dp else 5.dp

            val dotColors: List<Long> = if (isFuture) {
                emptyList()
            } else {
                buildList {
                    for (habit in habits) {
                        when (habit.statusOn(iso, today)) {
                            DayStatus.COMPLETED -> add(habit.colorHex)
                            DayStatus.SLIPPED -> add(HabitPresets.SLIP_COLOR_HEX)
                            else -> Unit
                        }
                    }
                }.take(if (isTinyCell) 4 else 8)
            }

            val emojiMarkers: String = if (isFuture || markerStyle == CalendarMarkerStyle.DOTS) {
                ""
            } else {
                val maxEmoji = if (isTinyCell) 3 else 6
                buildString {
                    var count = 0
                    for (habit in habits) {
                        val st = habit.statusOn(iso, today)
                        if (st == DayStatus.COMPLETED) {
                            if (count < maxEmoji) append(habit.emoji.ifBlank { "•" })
                            count++
                        } else if (st == DayStatus.SLIPPED) {
                            if (count < maxEmoji) append("✕")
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
                            mod.clickable(
                                actionRunCallback<SetViewModeAction>(
                                    actionParametersOf(
                                        HabitWidgetKeys.PARAM_VIEW_MODE to WidgetViewMode.WEEK_MATRIX.name
                                    )
                                )
                            )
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
                        fontSize = if (isTinyCell) 10.sp else 11.sp,
                        fontWeight = if (isToday || dotColors.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                )

                if (markerStyle == CalendarMarkerStyle.DOTS && dotColors.isNotEmpty()) {
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    val dotRows = dotColors.chunked(4)
                    for (dotRow in dotRows) {
                        Row(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (i in dotRow.indices) {
                                if (i > 0) Spacer(modifier = GlanceModifier.width(2.dp))
                                Box(
                                    modifier = GlanceModifier
                                        .size(dotSize)
                                        .cornerRadius(dotSize / 2)
                                        .background(ColorProvider(Color(dotRow[i]))),
                                ) {}
                            }
                        }
                        Spacer(modifier = GlanceModifier.height(1.dp))
                    }
                } else if (markerStyle == CalendarMarkerStyle.EMOJI && emojiMarkers.isNotEmpty()) {
                    Text(
                        text = emojiMarkers,
                        maxLines = if (isTinyCell) 1 else 2,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = if (isTinyCell) 7.sp else if (cellHeight >= 38.dp) 9.sp else 8.sp,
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
    pillSize: Dp,
    interactive: Boolean,
    modifier: GlanceModifier,
) {
    Box(
        modifier = modifier.padding(1.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (cell != null) {
            val dayFontSize = when {
                pillSize < 23.dp -> 10.sp
                pillSize >= 30.dp -> 13.sp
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
private fun MiniCircleButton(
    label: String,
    size: Dp = 24.dp,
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
