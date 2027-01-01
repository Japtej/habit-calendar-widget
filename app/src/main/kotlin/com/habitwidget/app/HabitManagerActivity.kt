package com.habitwidget.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.habitwidget.app.data.CalendarMarkerStyle
import com.habitwidget.app.data.Habit
import com.habitwidget.app.data.HabitPresets
import com.habitwidget.app.data.HabitRepository
import com.habitwidget.app.data.HabitType
import com.habitwidget.app.data.StreakCalculator
import com.habitwidget.app.ui.theme.HabitWidgetTheme
import com.habitwidget.app.widget.HabitCalendarWidgetReceiver
import com.habitwidget.app.widget.HabitWidgetUpdater
import kotlinx.coroutines.launch
import java.time.YearMonth

class HabitManagerActivity : ComponentActivity() {

    private var targetWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private var isConfigureLaunch: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        isConfigureLaunch = intent?.action == AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
        targetWidgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            intent?.getIntExtra(EXTRA_WIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
                ?: AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (isConfigureLaunch) {
            setResult(Activity.RESULT_CANCELED)
        }

        // Publish generated Glance widget preview on Android 15/16+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            lifecycleScope.launch {
                try {
                    GlanceAppWidgetManager(this@HabitManagerActivity)
                        .setWidgetPreviews(HabitCalendarWidgetReceiver::class)
                } catch (_: Exception) {
                    // Rate-limited or unsupported launcher; fallback XML preview is used
                }
            }
        }

        val repo = HabitRepository(this)

        setContent {
            HabitWidgetTheme {
                HabitManagerScreen(
                    repo = repo,
                    targetWidgetId = targetWidgetId,
                    isConfigureLaunch = isConfigureLaunch,
                    onSelectHabitForWidget = { habitId ->
                        if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            repo.setWidgetHabitId(targetWidgetId, habitId)
                            lifecycleScope.launch {
                                HabitWidgetUpdater.updateAllWidgets(this@HabitManagerActivity)
                                if (isConfigureLaunch) {
                                    val result = Intent().putExtra(
                                        AppWidgetManager.EXTRA_APPWIDGET_ID,
                                        targetWidgetId,
                                    )
                                    setResult(Activity.RESULT_OK, result)
                                }
                                finish()
                            }
                        }
                    },
                    onPinWidget = { requestPinWidget() },
                    onDone = {
                        if (isConfigureLaunch && targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                            val result = Intent().putExtra(
                                AppWidgetManager.EXTRA_APPWIDGET_ID,
                                targetWidgetId,
                            )
                            setResult(Activity.RESULT_OK, result)
                        }
                        finish()
                    },
                )
            }
        }
    }

    private fun requestPinWidget() {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, HabitCalendarWidgetReceiver::class.java)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(
                this,
                "Long-press your home screen → Widgets → Habit Calendar",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    companion object {
        const val EXTRA_WIDGET_ID = "extra_habit_widget_id"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HabitManagerScreen(
    repo: HabitRepository,
    targetWidgetId: Int,
    isConfigureLaunch: Boolean,
    onSelectHabitForWidget: (String) -> Unit,
    onPinWidget: () -> Unit,
    onDone: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var habits by remember { mutableStateOf(repo.getHabits()) }
    var selectedWidgetHabitId by remember {
        mutableStateOf(
            if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                repo.getWidgetHabitId(targetWidgetId)
            } else null
        )
    }
    var editingHabit by remember { mutableStateOf<Habit?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var markerStyle by remember { mutableStateOf(repo.getCalendarMarkerStyle()) }

    fun refreshAll() {
        habits = repo.getHabits()
        if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            selectedWidgetHabitId = repo.getWidgetHabitId(targetWidgetId)
        }
        scope.launch {
            HabitWidgetUpdater.updateAllWidgets(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                "Widget Habits"
                            } else {
                                "Habit Widget"
                            },
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                "Tap a habit to focus on calendar, or manage settings"
                            } else {
                                "Manage habits & widget display settings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID || isConfigureLaunch) {
                        TextButton(onClick = onDone) {
                            Text("Done")
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (targetWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
                    FilledTonalButton(
                        onClick = onPinWidget,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("+ Pin Widget")
                    }
                }
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("+ New Habit")
                }
            }

            // Widget Display Setting: Color Dots vs Emojis on Monthly Calendar
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Month Calendar Markers",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Choose how completed habits appear on the unified month grid",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = markerStyle == CalendarMarkerStyle.DOTS,
                            onClick = {
                                markerStyle = CalendarMarkerStyle.DOTS
                                repo.setCalendarMarkerStyle(CalendarMarkerStyle.DOTS)
                                refreshAll()
                            },
                            label = { Text("● Dots") },
                        )
                        FilterChip(
                            selected = markerStyle == CalendarMarkerStyle.EMOJI,
                            onClick = {
                                markerStyle = CalendarMarkerStyle.EMOJI
                                repo.setCalendarMarkerStyle(CalendarMarkerStyle.EMOJI)
                                refreshAll()
                            },
                            label = { Text("😀 Emoji") },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (habits.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No habits yet. Tap \"+ New Habit\" to start tracking!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val currentMonth = YearMonth.now()
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(habits, key = { it.id }) { habit ->
                        val stats = StreakCalculator.calculateStats(
                            habit = habit,
                            displayMonth = currentMonth,
                        )
                        val isAssigned = habit.id == selectedWidgetHabitId
                        HabitRowCard(
                            habit = habit,
                            currentStreak = stats.currentStreak,
                            bestStreak = stats.bestStreak,
                            monthCompleted = stats.completedInMonth,
                            monthSlipped = stats.slippedInMonth,
                            monthTotal = stats.totalDaysInMonth,
                            isAssignedToWidget = isAssigned,
                            canAssignToWidget = targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID,
                            onSelect = { onSelectHabitForWidget(habit.id) },
                            onEdit = { editingHabit = habit },
                            onDelete = {
                                repo.deleteHabit(habit.id)
                                refreshAll()
                            },
                        )
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showAddDialog) {
        val usedColors = habits.map { it.colorHex }.toSet()
        val nextColor = HabitPresets.colors.firstOrNull { it.colorHex !in usedColors }?.colorHex
            ?: HabitPresets.colors[habits.size % HabitPresets.colors.size].colorHex
        HabitEditorDialog(
            title = "New Habit",
            initialName = "",
            initialEmoji = "",
            initialColorHex = nextColor,
            initialType = HabitType.BUILD,
            initialDailyTarget = 1,
            initialUnit = "",
            onDismiss = { showAddDialog = false },
            onSave = { name, emoji, colorHex, type, dailyTarget, unit ->
                val created = repo.addHabit(
                    name = name,
                    emoji = emoji,
                    colorHex = colorHex,
                    type = type,
                    dailyTarget = dailyTarget,
                    unit = unit,
                )
                showAddDialog = false
                if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    repo.setWidgetHabitId(targetWidgetId, created.id)
                }
                refreshAll()
            },
        )
    }

    editingHabit?.let { habit ->
        HabitEditorDialog(
            title = "Edit Habit",
            initialName = habit.name,
            initialEmoji = habit.emoji,
            initialColorHex = habit.colorHex,
            initialType = habit.type,
            initialDailyTarget = habit.effectiveTarget,
            initialUnit = habit.unit,
            onDismiss = { editingHabit = null },
            onSave = { name, emoji, colorHex, type, dailyTarget, unit ->
                repo.updateHabit(
                    id = habit.id,
                    name = name,
                    emoji = emoji,
                    colorHex = colorHex,
                    type = type,
                    dailyTarget = dailyTarget,
                    unit = unit,
                )
                editingHabit = null
                refreshAll()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitRowCard(
    habit: Habit,
    currentStreak: Int,
    bestStreak: Int,
    monthCompleted: Int,
    monthSlipped: Int,
    monthTotal: Int,
    isAssignedToWidget: Boolean,
    canAssignToWidget: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = Color(habit.colorHex)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canAssignToWidget) Modifier.clickable(onClick = onSelect)
                else Modifier
            )
            .then(
                if (isAssignedToWidget) {
                    Modifier.border(2.dp, accent, RoundedCornerShape(18.dp))
                } else Modifier
            ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    val badgeText = habit.emoji.ifBlank {
                        habit.name.firstOrNull()?.uppercase() ?: "•"
                    }
                    Text(
                        text = badgeText,
                        fontSize = if (habit.emoji.isNotBlank()) 20.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                    )

                    val modeLabel = when {
                        habit.type == HabitType.AVOID -> "Avoid"
                        habit.effectiveTarget > 1 && habit.unit.isNotBlank() ->
                            "${habit.effectiveTarget} ${habit.unit}/day"
                        habit.effectiveTarget > 1 -> "${habit.effectiveTarget}/day"
                        else -> null
                    }

                    if (modeLabel != null || isAssignedToWidget) {
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (modeLabel != null) {
                                Surface(
                                    color = if (habit.type == HabitType.AVOID) {
                                        Color(HabitPresets.SLIP_COLOR_HEX).copy(alpha = 0.15f)
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = modeLabel,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (habit.type == HabitType.AVOID) {
                                            Color(HabitPresets.SLIP_COLOR_HEX)
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (isAssignedToWidget) {
                                Surface(
                                    color = accent.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = "Active on widget",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val summary = if (habit.type == HabitType.AVOID) {
                    "🔥 ${currentStreak}d clean · 🏆 ${bestStreak}d · $monthCompleted clean, $monthSlipped slips"
                } else {
                    "🔥 ${currentStreak}d streak · 🏆 ${bestStreak}d best · $monthCompleted/$monthTotal mo"
                }
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        onClick = onEdit,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                    }
                    TextButton(
                        onClick = onDelete,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Delete",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitEditorDialog(
    title: String,
    initialName: String,
    initialEmoji: String,
    initialColorHex: Long,
    initialType: HabitType,
    initialDailyTarget: Int,
    initialUnit: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, HabitType, Int, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var emoji by remember { mutableStateOf(initialEmoji) }
    var colorHex by remember { mutableLongStateOf(initialColorHex) }
    var type by remember { mutableStateOf(initialType) }
    var dailyTarget by remember { mutableIntStateOf(initialDailyTarget.coerceIn(1, 50)) }
    var unit by remember { mutableStateOf(initialUnit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Positive vs Negative habit type selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = type == HabitType.BUILD,
                        onClick = { type = HabitType.BUILD },
                        label = { Text("✓ Build Habit") },
                        modifier = Modifier.weight(1f),
                    )
                    FilterChip(
                        selected = type == HabitType.AVOID,
                        onClick = { type = HabitType.AVOID },
                        label = { Text("✕ Avoid Habit") },
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { input ->
                            // Keep it compact (up to a single grapheme/emoji sequence)
                            if (input.length <= 4) emoji = input
                        },
                        label = { Text("Emoji") },
                        placeholder = { Text("😀") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Habit name") },
                        placeholder = {
                            Text(
                                if (type == HabitType.AVOID) "e.g. No Sugar"
                                else "e.g. Drink Water"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Multi-count daily target (for BUILD habits)
                if (type == HabitType.BUILD) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column {
                            Text(
                                text = "Times per day",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { if (dailyTarget > 1) dailyTarget-- },
                                    modifier = Modifier.size(36.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                ) {
                                    Text("−", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = dailyTarget.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                OutlinedButton(
                                    onClick = { if (dailyTarget < 50) dailyTarget++ },
                                    modifier = Modifier.size(36.dp),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                                ) {
                                    Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (dailyTarget > 1) {
                            OutlinedTextField(
                                value = unit,
                                onValueChange = { unit = it },
                                label = { Text("Unit (optional)") },
                                placeholder = { Text("glasses") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Tap a day once for ✓ Clean (builds streak), twice for ✕ Slipped (red), third time to clear.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HabitPresets.colors.forEach { preset ->
                        val selected = preset.colorHex == colorHex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color(preset.colorHex))
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            2.5.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            CircleShape,
                                        )
                                    } else Modifier
                                )
                                .clickable { colorHex = preset.colorHex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Text(
                                    text = "✓",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, emoji, colorHex, type, dailyTarget, unit) },
                enabled = name.isNotBlank(),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
