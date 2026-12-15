package app.hammock.data.local

import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    @TypeConverter
    fun instantToMillis(value: Instant?): Long? = value?.toEpochMilli()

    @TypeConverter
    fun millisToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun localDateToEpochDay(value: LocalDate?): Long? = value?.toEpochDay()

    @TypeConverter
    fun epochDayToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter
    fun stringListToJson(value: List<String>): String = Json.encodeToString(stringList, value)

    @TypeConverter
    fun jsonToStringList(value: String): List<String> = runCatching { Json.decodeFromString(stringList, value) }
        .getOrDefault(emptyList())

    private companion object {
        val stringList = ListSerializer(String.serializer())
    }
}
