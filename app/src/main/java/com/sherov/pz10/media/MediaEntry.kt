package com.sherov.pz10.media

import android.net.Uri

data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val dateAdded: Long
)
