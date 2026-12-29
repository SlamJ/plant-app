package com.slamj.spira

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

private const val LONGEST = 1280

/** Where the camera app writes, and the address it gets for that. */
fun shot(c: Context): Pair<File, Uri> {
    val f = File(c.cacheDir, "shots/shot.jpg").apply { parentFile!!.mkdirs(); delete() }
    return f to FileProvider.getUriForFile(c, "com.slamj.spira.files", f)
}

/** Keeps a smaller copy of a picture, the right way up. Returns its name, or null when it can't be read. */
suspend fun keep(app: SpiraApp, from: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, from)) { decoder, info, _ ->
            val side = max(info.size.width, info.size.height)
            if (side > LONGEST) decoder.setTargetSize(max(1, info.size.width * LONGEST / side), max(1, info.size.height * LONGEST / side))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
        val name = "p${System.currentTimeMillis()}.jpg"
        app.photos.mkdirs()
        File(app.photos, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        name
    }.getOrNull()
}

/** The plant's photo, or a flower when it has none. [small] reads it at a quarter of the size. */
@Composable
fun Photo(name: String, modifier: Modifier, small: Boolean = false) {
    val app = LocalContext.current.applicationContext as SpiraApp
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, name, small) {
        value = if (name.isEmpty()) null else withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(File(app.photos, name).path, BitmapFactory.Options().apply { inSampleSize = if (small) 4 else 1 })?.asImageBitmap()
        }
    }
    val shown = image
    if (shown != null) Image(shown, "Photo", modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.LocalFlorist, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
