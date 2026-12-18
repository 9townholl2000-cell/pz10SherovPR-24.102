package com.sherov.pz10.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.video.VideoFrameDecoder
import com.sherov.pz10.media.MediaEntry
import com.sherov.pz10.media.copyMedia
import com.sherov.pz10.media.createMediaUri
import com.sherov.pz10.media.deleteOwnUri
import com.sherov.pz10.media.deleteRequest
import com.sherov.pz10.media.loadMedia
import kotlinx.coroutines.launch

private val tabs = listOf("Все", "Фото", "Видео")

private fun requiredPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VIDEO
    )
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun checkPermission(context: Context): Boolean = requiredPermissions().any {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun GalleryScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mediaList by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<MediaEntry?>(null) }
    var hasPermission by remember { mutableStateOf(checkPermission(context)) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val imageLoader = remember {
        ImageLoader.Builder(context).components { add(VideoFrameDecoder.Factory()) }.build()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { hasPermission = checkPermission(context) }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selected = null
            reloadKey++
        }
    }

    fun onCameraResult(saved: Boolean) {
        val uri = cameraUri ?: return
        if (!saved) deleteOwnUri(context, uri)
        cameraUri = null
        reloadKey++
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { onCameraResult(it) }
    val captureVideo = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { onCameraResult(it) }

    fun openCamera(isVideo: Boolean) {
        val name = (if (isVideo) "VID_" else "IMG_") + System.currentTimeMillis() + (if (isVideo) ".mp4" else ".jpg")
        val uri = createMediaUri(context, name, isVideo) ?: return
        cameraUri = uri
        try {
            if (isVideo) captureVideo.launch(uri) else takePicture.launch(uri)
        } catch (e: ActivityNotFoundException) {
            onCameraResult(false)
            Toast.makeText(context, "Нет приложения камеры", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(requiredPermissions())
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = checkPermission(context)
        reloadKey++
    }

    LaunchedEffect(hasPermission, reloadKey) {
        if (hasPermission) mediaList = loadMedia(context)
    }

    val filteredMedia = when (selectedTab) {
        1 -> mediaList.filter { !it.isVideo }
        2 -> mediaList.filter { it.isVideo }
        else -> mediaList
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(12.dp)
        ) {
            Text("Моя галерея", style = MaterialTheme.typography.headlineMedium)

            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { openCamera(isVideo = false) }) { Text("Снять фото") }
                OutlinedButton(onClick = { openCamera(isVideo = true) }) { Text("Снять видео") }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title) }
                    )
                }
            }

            when {
                !hasPermission -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Нет доступа к фотографиям и видео")
                    Button(onClick = { permissionLauncher.launch(requiredPermissions()) }) {
                        Text("Предоставить доступ")
                    }
                }

                filteredMedia.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Медиафайлы не найдены")
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items = filteredMedia, key = { it.uri.toString() }) { item ->
                        Thumbnail(item, imageLoader) { selected = item }
                    }
                }
            }
        }
    }

    selected?.let { item ->
        MediaViewer(
            item = item,
            onCopy = {
                scope.launch {
                    val ok = copyMedia(context, item)
                    Toast.makeText(context, if (ok) "Копия сохранена" else "Не удалось скопировать", Toast.LENGTH_SHORT).show()
                    selected = null
                    reloadKey++
                }
            },
            onDelete = {
                deleteLauncher.launch(IntentSenderRequest.Builder(deleteRequest(context, item)).build())
            },
            onDismiss = { selected = null }
        )
    }
}

@Composable
private fun Thumbnail(item: MediaEntry, imageLoader: ImageLoader, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = item.uri,
            contentDescription = item.name,
            imageLoader = imageLoader,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Text(
                text = "▶",
                fontSize = 22.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
