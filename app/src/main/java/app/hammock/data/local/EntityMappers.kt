package app.hammock.data.local

import app.hammock.domain.model.MediaItem
import app.hammock.domain.model.MediaList
import app.hammock.domain.model.MediaMetadata
import app.hammock.domain.model.Progress
import app.hammock.domain.model.TvEpisode
import java.time.Instant

fun MediaItemEntity.toDomain() = MediaItem(
    id = id,
    type = type,
    source = source,
    externalId = externalId,
    title = title,
    subtitle = subtitle,
    year = year,
    imageRef = imageRef,
    overview = overview,
    genres = genres,
    runtimeMinutes = runtimeMinutes,
    totalUnits = totalUnits,
    releaseDate = releaseDate,
    status = status,
    rating = rating,
    note = note,
    addedAt = addedAt,
    startedAt = startedAt,
    finishedAt = finishedAt,
    lastRefreshedAt = lastRefreshedAt
)

/** A new library row from source metadata. */
fun MediaMetadata.toNewEntity(now: Instant, refreshedAt: Instant) = MediaItemEntity(
    type = type,
    source = source,
    externalId = externalId,
    title = title,
    subtitle = subtitle,
    year = year,
    imageRef = imageRef,
    overview = overview,
    genres = genres,
    runtimeMinutes = runtimeMinutes,
    totalUnits = totalUnits,
    releaseDate = releaseDate,
    addedAt = now,
    lastRefreshedAt = refreshedAt
)

/** Refreshes source metadata and keeps every user field. Blank new values keep the old ones. */
fun MediaItemEntity.withMetadata(meta: MediaMetadata, refreshedAt: Instant) = copy(
    title = meta.title,
    subtitle = meta.subtitle ?: subtitle,
    year = meta.year ?: year,
    imageRef = meta.imageRef ?: imageRef,
    overview = meta.overview ?: overview,
    genres = meta.genres.ifEmpty { genres },
    runtimeMinutes = meta.runtimeMinutes ?: runtimeMinutes,
    totalUnits = meta.totalUnits ?: totalUnits,
    releaseDate = meta.releaseDate ?: releaseDate,
    lastRefreshedAt = refreshedAt
)

fun ListEntity.toDomain() = MediaList(
    id = id,
    name = name,
    iconKey = iconKey,
    sortOrder = sortOrder,
    isDefault = isDefault,
    createdAt = createdAt
)

fun ProgressEntity.toDomain() = Progress(
    itemId = itemId,
    season = season,
    episode = episode,
    page = page,
    percent = percent,
    milestoneNote = milestoneNote,
    updatedAt = updatedAt
)

fun TvEpisodeEntity.toDomain() = TvEpisode(
    itemId = itemId,
    season = season,
    episode = episode,
    title = title,
    airDate = airDate,
    watched = watched
)
