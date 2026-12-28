package app.hibou.tracker.data.db

import androidx.room.TypeConverter
import java.time.Instant

class Converters {
    @TypeConverter
    fun toEpochSecond(instant: Instant): Long = instant.epochSecond

    @TypeConverter
    fun fromEpochSecond(second: Long): Instant = Instant.ofEpochSecond(second)
}
