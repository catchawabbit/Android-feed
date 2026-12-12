package app.yourfeed.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

data class Memory(val uri: Uri, val yearsAgo: Int, val thumbnail: Bitmap)

object PhotosSource {
    /** Photos taken on today's date in earlier years, newest year first, a few per year. */
    suspend fun onThisDay(context: Context, max: Int = 8): List<Memory> = withContext(Dispatchers.IO) {
        if (!Access.photos(context)) return@withContext emptyList()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val result = mutableListOf<Memory>()
        for (years in 1..15) {
            if (result.size >= max) break
            val day = today.minusYears(years.toLong())
            val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                "${MediaStore.Images.Media.DATE_TAKEN} >= ? AND ${MediaStore.Images.Media.DATE_TAKEN} < ?",
                arrayOf(from.toString(), to.toString()),
                "${MediaStore.Images.Media.DATE_TAKEN} DESC",
            )?.use { c ->
                var perYear = 0
                while (c.moveToNext() && perYear < 3 && result.size < max) {
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                    val thumb = runCatching { context.contentResolver.loadThumbnail(uri, Size(360, 360), null) }.getOrNull()
                        ?: continue
                    result += Memory(uri, years, thumb)
                    perYear++
                }
            }
        }
        result
    }
}
