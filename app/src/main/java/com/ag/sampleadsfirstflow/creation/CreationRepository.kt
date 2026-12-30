package com.ag.sampleadsfirstflow.creation

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.ag.sampleadsfirstflow.effect.audio.MusicMuxer
import com.ag.sampleadsfirstflow.effect.audio.Song
import com.ag.sampleadsfirstflow.effect.model.EffectChoice
import com.ag.sampleadsfirstflow.effect.model.Feature
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Saved videos and photos of the user, kept in private storage until they are exported. */
class CreationRepository(private val context: Context) {
    private val folder = File(context.filesDir, "HandTracking")
    private val drafts = File(context.cacheDir, "drafts")
    private val _creations = MutableStateFlow<List<Creation>>(emptyList())

    /** Newest first. Filled by [refresh]. */
    val creations: StateFlow<List<Creation>> = _creations.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _creations.value = folder.listFiles().orEmpty()
            .mapNotNull(Creation::fromFile)
            .sortedByDescending { it.createdAt }
    }

    fun newDraft(isVideo: Boolean): File {
        drafts.mkdirs()
        return File(drafts, "${System.currentTimeMillis()}.${if (isVideo) "mp4" else "jpg"}")
    }

    suspend fun clearDrafts() = withContext(Dispatchers.IO) { drafts.listFiles().orEmpty().forEach(File::delete) }

    suspend fun writePhoto(bitmap: Bitmap): File = withContext(Dispatchers.IO) {
        newDraft(isVideo = false).also { file ->
            file.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) throw IOException("Cannot write photo")
            }
        }
    }

    /** Moves [draft] into the collection, mixing in [song] when there is one. */
    suspend fun save(draft: File, choice: EffectChoice, song: Song?, onProgress: (Float) -> Unit): Creation =
        withContext(Dispatchers.IO) {
            folder.mkdirs()
            val isVideo = draft.extension == "mp4"
            val target = File(folder, Creation.fileName(isVideo, choice, System.currentTimeMillis()))
            // Written under another name first, so a killed app never leaves half a video in the list.
            val partial = File(drafts, "${target.name}.part")
            try {
                if (isVideo && song != null) {
                    MusicMuxer(context).addMusic(draft, song.asset, partial, onProgress)
                } else {
                    draft.copyTo(partial, overwrite = true)
                }
                if (!partial.renameTo(target)) throw IOException("Cannot save ${target.name}")
            } finally {
                partial.delete()
            }
            draft.delete()
            onProgress(1f)
            refresh()
            Creation.fromFile(target) ?: throw IOException("Unreadable name ${target.name}")
        }

    suspend fun delete(creation: Creation) {
        withContext(Dispatchers.IO) { creation.file.delete() }
        refresh()
    }

    /** Copies to Movies/HandTracking or Pictures/HandTracking and returns that folder. */
    suspend fun export(creation: Creation): String = withContext(Dispatchers.IO) {
        val root = if (creation.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val relative = "$root/HandTracking"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportToMediaStore(creation, relative)
        } else {
            @Suppress("DEPRECATION")
            val target = File(Environment.getExternalStoragePublicDirectory(root), "HandTracking/${creation.file.name}")
            target.parentFile?.mkdirs()
            creation.file.copyTo(target, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(creation.mimeType), null)
        }
        relative
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun exportToMediaStore(creation: Creation, relative: String) {
        val collection = if (creation.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, creation.file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, creation.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore refused the file")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IOException("Cannot open $uri")
            output.use { out -> creation.file.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    fun shareIntent(creation: Creation): Intent {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.creation.provider", creation.file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = creation.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null)
    }

    /** First frame of a video, or the photo itself, scaled to about [size] pixels. */
    suspend fun thumbnail(file: File, size: Int): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (file.extension == "mp4") videoFrame(file, size) else photo(file, size)
        }.getOrNull()
    }

    private fun videoFrame(file: File, size: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            val frame = retriever.getFrameAtTime(0) ?: return null
            val scale = size.toFloat() / minOf(frame.width, frame.height)
            if (scale >= 1f) return frame
            return Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt(), (frame.height * scale).toInt(), true)
        } finally {
            retriever.release()
        }
    }

    private fun photo(file: File, size: Int): Bitmap? {
        val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, options)
        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= size) sample *= 2
        return android.graphics.BitmapFactory.decodeFile(
            file.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = sample },
        )
    }
}

/** One saved file. Its name carries everything the app needs to know about it. */
data class Creation(
    val file: File,
    val isVideo: Boolean,
    val feature: Feature,
    val effectId: String,
    val createdAt: Long,
) {
    val id: String get() = file.name
    val mimeType: String get() = if (isVideo) "video/mp4" else "image/jpeg"

    companion object {
        private val NAME = Regex("""(VID|IMG)-([a-z]+)-([a-z0-9_]+)-(\d+)\.(mp4|jpg)""")

        fun fileName(isVideo: Boolean, choice: EffectChoice, createdAt: Long): String {
            val (prefix, extension) = if (isVideo) "VID" to "mp4" else "IMG" to "jpg"
            return "$prefix-${choice.feature.id}-${choice.id}-$createdAt.$extension"
        }

        fun fromFile(file: File): Creation? {
            val (prefix, feature, effect, time) = NAME.matchEntire(file.name)?.destructured ?: return null
            return Creation(file, prefix == "VID", Feature.fromId(feature) ?: return null, effect, time.toLong())
        }
    }
}
