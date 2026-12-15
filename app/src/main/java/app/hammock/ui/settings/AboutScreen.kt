package app.hammock.ui.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.hammock.BuildConfig
import app.hammock.R
import app.hammock.ui.components.ChromeButton
import app.hammock.ui.components.GroupedGap
import app.hammock.ui.components.HEADER_RANGE
import app.hammock.ui.components.HeaderCollapse
import app.hammock.ui.components.ScreenHeader
import app.hammock.ui.components.SectionHeader
import app.hammock.ui.components.SkyScaffold
import app.hammock.ui.components.groupedShape
import app.hammock.ui.components.rememberHeaderCollapse
import app.hammock.ui.motion.entrance
import app.hammock.ui.theme.HammockTheme

object AboutTestTags {
    const val CONTENT = "about-content"
}

/** About: the app's mark, name and version, then where its details come from, each with a link. */
@Composable
fun AboutScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val rangePx = with(LocalDensity.current) { HEADER_RANGE.toPx() }
    val collapse = rememberHeaderCollapse(rangePx)
    val uriHandler = LocalUriHandler.current
    SkyScaffold(
        collapse = collapse,
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        header = {
            ScreenHeader(
                title = stringResource(R.string.about_title),
                subtitle = null,
                collapse = collapse,
                leading = { ChromeButton(R.drawable.ic_arrow_back, stringResource(R.string.action_back), onBack) }
            )
        }
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = spacing.screenEdge,
                end = spacing.screenEdge,
                top = spacing.sm,
                bottom = spacing.section + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(GroupedGap),
            modifier = Modifier
                .fillMaxSize()
                .testTag(AboutTestTags.CONTENT)
        ) {
            item(key = "app") { AppCard(Modifier.entrance(0)) }
            item(key = "sources-heading", contentType = "heading") {
                SectionHeader(
                    stringResource(R.string.about_sources),
                    Modifier.padding(top = spacing.section, bottom = spacing.sm - GroupedGap)
                )
            }
            itemsIndexed(SourceCredits, key = { _, it -> it.site }) { index, credit ->
                CreditRow(
                    credit,
                    groupedShape(index, SourceCredits.size),
                    onOpen = { uriHandler.openUri(credit.url) },
                    modifier = Modifier.entrance(index + 1)
                )
            }
        }
    }
}

/** The app's mark on a sunset disc, its name, version and what it's for. */
@Composable
private fun AppCard(modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    val sunset = HammockTheme.sunset
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
        modifier = modifier
            .fillMaxWidth()
            .clip(HammockTheme.tokens.cardShape)
            .background(HammockTheme.cardColor)
            .padding(horizontal = spacing.card, vertical = spacing.xl)
            .semantics(mergeDescendants = true) {}
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(MARK_DISC)
                .background(Brush.verticalGradient(listOf(sunset.sunCore, sunset.sunGlow)), CircleShape)
        ) {
            Icon(
                painterResource(R.drawable.ic_notification),
                contentDescription = null,
                tint = scheme.surface,
                modifier = Modifier.size(MARK_ICON)
            )
        }
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            color = scheme.onSurface,
            modifier = Modifier
                .padding(top = spacing.md)
                .semantics { heading() }
        )
        Text(
            stringResource(R.string.settings_app_body, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** A data source's credit: what it provides, the line it asks for, and a link to its site. */
private data class SourceCredit(
    @StringRes val title: Int,
    @StringRes val body: Int,
    val site: String,
    val url: String,
    @DrawableRes val logo: Int? = null
)

private val SourceCredits = listOf(
    SourceCredit(
        R.string.settings_credit_tmdb_title,
        R.string.settings_credit_tmdb,
        "themoviedb.org",
        "https://www.themoviedb.org",
        logo = R.drawable.tmdb_logo
    ),
    SourceCredit(
        R.string.settings_credit_igdb_title,
        R.string.settings_credit_igdb,
        "igdb.com",
        "https://www.igdb.com"
    ),
    SourceCredit(
        R.string.settings_credit_open_library_title,
        R.string.settings_credit_open_library,
        "openlibrary.org",
        "https://openlibrary.org"
    )
)

/** A source's credit: its logo when it asks for one, then what it provides and its line. */
@Composable
private fun CreditRow(credit: SourceCredit, shape: Shape, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val spacing = HammockTheme.spacing
    val scheme = MaterialTheme.colorScheme
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HammockTheme.cardColor)
            .clickable(
                onClickLabel = stringResource(R.string.settings_open_link, credit.site),
                role = Role.Button,
                onClick = onOpen
            )
            .padding(horizontal = spacing.card, vertical = spacing.lg)
            .semantics(mergeDescendants = true) {}
    ) {
        credit.logo?.let {
            Image(
                painterResource(it),
                contentDescription = stringResource(R.string.settings_tmdb_logo),
                modifier = Modifier.padding(bottom = spacing.sm)
            )
        }
        Text(stringResource(credit.title), style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
        Text(stringResource(credit.body), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Text(credit.site, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
    }
}

private val MARK_DISC = 72.dp
private val MARK_ICON = 40.dp

@PreviewLightDark
@Composable
private fun AboutScreenPreview() {
    HammockTheme { AboutScreen(onBack = {}) }
}
