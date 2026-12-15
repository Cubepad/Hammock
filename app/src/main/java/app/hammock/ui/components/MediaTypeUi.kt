package app.hammock.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.hammock.R
import app.hammock.domain.model.MediaType
import app.hammock.domain.model.Source
import app.hammock.ui.theme.HammockTheme

@DrawableRes
fun MediaType.iconRes(): Int = when (this) {
    MediaType.MOVIE -> R.drawable.ic_movie
    MediaType.TV -> R.drawable.ic_tv
    MediaType.BOOK -> R.drawable.ic_menu_book
    MediaType.GAME -> R.drawable.ic_sports_esports
}

/** Filled icon, used for the selected navigation item and badges. */
@DrawableRes
fun MediaType.filledIconRes(): Int = when (this) {
    MediaType.MOVIE -> R.drawable.ic_movie_filled
    MediaType.TV -> R.drawable.ic_tv_filled
    MediaType.BOOK -> R.drawable.ic_menu_book_filled
    MediaType.GAME -> R.drawable.ic_sports_esports_filled
}

/** The order of importance used by the navigation bar. */
val MediaTypeNavOrder = listOf(MediaType.MOVIE, MediaType.TV, MediaType.GAME, MediaType.BOOK)

/** Singular label: "Movie", "TV", "Book", "Game". */
@StringRes
fun MediaType.labelRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.media_type_movie
    MediaType.TV -> R.string.media_type_tv
    MediaType.BOOK -> R.string.media_type_book
    MediaType.GAME -> R.string.media_type_game
}

/** Plural label for group headers and filters: "Movies", "TV", "Books", "Games". */
@StringRes
fun MediaType.pluralLabelRes(): Int = when (this) {
    MediaType.MOVIE -> R.string.media_type_movies
    MediaType.TV -> R.string.media_type_tv_plural
    MediaType.BOOK -> R.string.media_type_books
    MediaType.GAME -> R.string.media_type_games
}

@StringRes
fun Source.nameRes(): Int = when (this) {
    Source.TMDB -> R.string.source_tmdb
    Source.IGDB -> R.string.source_igdb
    Source.OPEN_LIBRARY -> R.string.source_open_library
}

/** Small tinted chip naming the media type. Tints are only ever used at this size. */
@Composable
fun MediaTypeChip(
    type: MediaType,
    modifier: Modifier = Modifier,
    container: Color = HammockTheme.mediaTints.forType(type).container,
    content: Color = HammockTheme.mediaTints.forType(type).content
) {
    Surface(color = container, contentColor = content, shape = CircleShape, modifier = modifier) {
        Text(
            text = stringResource(type.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = HammockTheme.spacing.sm, vertical = HammockTheme.spacing.xs / 2)
        )
    }
}

@PreviewLightDark
@Composable
private fun MediaTypeChipPreview() {
    HammockTheme {
        Surface {
            androidx.compose.foundation.layout.Row(Modifier.padding(HammockTheme.spacing.lg)) {
                MediaType.entries.forEach { MediaTypeChip(it, Modifier.padding(end = HammockTheme.spacing.sm)) }
            }
        }
    }
}
