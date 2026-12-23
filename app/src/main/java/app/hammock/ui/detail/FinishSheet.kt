package app.hammock.ui.detail

import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.hammock.R
import app.hammock.domain.model.MediaItem
import app.hammock.ui.motion.reduceMotion
import app.hammock.ui.theme.HammockTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/**
 * Straight after finishing, and whenever the stamp is tapped: stars, and the day it was finished
 * (today, yesterday or any earlier date). Each choice saves as it's made; Done only closes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FinishSheet(
    item: MediaItem,
    justFinished: Boolean,
    onRate: (Int) -> Unit,
    onDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
    extras: TitleExtrasUi = TitleExtrasUi()
) {
    val spacing = HammockTheme.spacing
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val finished = item.finishedAt?.atZone(zone)?.toLocalDate() ?: today
    var picking by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenEdge)
                .padding(bottom = spacing.xl)
        ) {
            Text(
                stringResource(if (justFinished) R.string.finish_sheet_title else R.string.finish_sheet_edit_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                item.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StarRow(item.rating, onRate)
            Text(
                stringResource(R.string.finish_sheet_when),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = spacing.sm)
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                FilterChip(
                    selected = finished == today,
                    onClick = { onDate(today) },
                    label = { Text(stringResource(R.string.finish_today)) }
                )
                FilterChip(
                    selected = finished == today.minusDays(1),
                    onClick = { onDate(today.minusDays(1)) },
                    label = { Text(stringResource(R.string.finish_yesterday)) }
                )
                val earlier = finished.isBefore(today.minusDays(1))
                FilterChip(
                    selected = earlier,
                    onClick = { picking = true },
                    label = { Text(if (earlier) longDate(finished) else stringResource(R.string.finish_pick_date)) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_schedule), contentDescription = null) }
                )
            }
            extras.state.next?.takeIf { justFinished }?.let { next ->
                Text(
                    stringResource(R.string.detail_next_in_series),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = spacing.sm)
                )
                NextInSeries(extras, next, beforeLeaving = onDismiss)
            }
            Button(
                onClick = onDismiss,
                contentPadding = ButtonDefaults.MediumContentPadding,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm)
                    .heightIn(min = ButtonDefaults.MediumContainerHeight)
            ) {
                Text(stringResource(R.string.finish_done), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
    if (picking) {
        FinishDatePicker(
            initial = finished,
            today = today,
            onPick = {
                picking = false
                onDate(it)
            },
            onDismiss = { picking = false }
        )
    }
}

/** A calendar for an earlier finish; days after today can't be chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinishDatePicker(initial: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The picker works in UTC midnights.
    val todayMillis = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            override fun isSelectableYear(year: Int) = year <= today.year
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    } ?: onDismiss()
                }
            ) { Text(stringResource(R.string.finish_pick_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    ) {
        DatePicker(state = state)
    }
}

@Composable
private fun longDate(date: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(date, locale) {
        val pattern = DateFormat.getBestDateTimePattern(locale, "dMMMyyyy")
        date.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}

/** Five stars; tapping the current rating again clears it. Stars light up one after another. */
@Composable
internal fun StarRow(rating: Int?, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier) {
        (1..5).forEach { star ->
            val on = rating != null && star <= rating
            val pop = remember { Animatable(1f) }
            val still = reduceMotion()
            LaunchedEffect(on) {
                if (on && !still) {
                    delay(star * STAR_STAGGER_MS)
                    pop.snapTo(0.5f)
                    pop.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
                }
            }
            IconToggleButton(
                checked = on,
                onCheckedChange = { onRate(star) },
                modifier = Modifier.graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                }
            ) {
                Icon(
                    painterResource(if (on) R.drawable.ic_star_filled else R.drawable.ic_star),
                    contentDescription = pluralStringResource(R.plurals.detail_stars, star, star),
                    tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private const val STAR_STAGGER_MS = 40L
