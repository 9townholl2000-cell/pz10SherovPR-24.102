package com.sherov.pz10.media

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val FOLDER = "Pz10"

suspend fun loadMedia(context: Context): List<MediaEntry> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val result = mutableListOf<MediaEntry>()
    val collections = listOf(
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true
    )
    val projection = arrayOf(
        MediaStore.MediaColumns._ID,
        MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.DATE_ADDED
    )
    collections.forEach { (collection, isVideo) ->
        try {
            resolver.query(collection, projection, null, null, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idColumn)
                    result.add(
                        MediaEntry(
                            id = id,
                            uri = ContentUris.withAppendedId(collection, id),
                            name = cursor.getString(nameColumn) ?: "без имени",
                            isVideo = isVideo,
                            dateAdded = cursor.getLong(dateColumn)
                        )
                    )
                }
            }
        } catch (e: SecurityException) {
        }
    }
    result.sortedByDescending { it.dateAdded }
}

fun createMediaUri(context: Context, name: String, isVideo: Boolean): Uri? {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/jpeg")
        val dir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/$FOLDER")
    }
    val collection = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    return context.contentResolver.insert(collection, values)
}

fun deleteOwnUri(context: Context, uri: Uri) {
    context.contentResolver.delete(uri, null, null)
}

suspend fun copyMedia(context: Context, item: MediaEntry): Boolean = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val target = createMediaUri(context, "copy_${item.name}", item.isVideo) ?: return@withContext false
    try {
        resolver.openInputStream(item.uri).use { input ->
            resolver.openOutputStream(target).use { output ->
                if (input == null || output == null) error("Файл не открылся")
                input.copyTo(output)
            }
        }
        true
    } catch (e: Exception) {
        resolver.delete(target, null, null)
        false
    }
}

fun deleteRequest(context: Context, item: MediaEntry): IntentSender =
    MediaStore.createDeleteRequest(context.contentResolver, listOf(item.uri)).intentSender
