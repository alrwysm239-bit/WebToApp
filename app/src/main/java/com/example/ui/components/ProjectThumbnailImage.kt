package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ProjectThumbnailGenerator
import com.example.ui.theme.LocalWebForgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

@Composable
fun ProjectThumbnailImage(
    projectId: Long,
    projectName: String,
    initialPath: String?,
    updatedAt: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = LocalWebForgeColors.current
    val thumbRevision by ProjectThumbnailGenerator.revision.collectAsStateWithLifecycle()

    val bitmap by produceState<Bitmap?>(
        initialValue = null,
        key1 = projectId,
        key2 = initialPath,
        key3 = updatedAt to thumbRevision,
    ) {
        value = withContext(Dispatchers.IO) {
            val resolvedPath = ProjectThumbnailGenerator.existingThumbnailPath(context, projectId)
                ?: initialPath?.takeIf { File(it).isFile && File(it).length() > 0L }
            resolvedPath?.let { path ->
                runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
            }
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = projectName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val monogram = projectName
                .trim()
                .split(Regex("""\s+"""))
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "WF" }
            val palette = listOf(
                ext.accent,
                ext.softViolet,
                ext.success,
                ext.warning,
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.secondary,
            )
            val idx = abs((projectId * 31L + projectName.hashCode()).toInt()) % palette.size
            val c1 = palette[idx]
            val c2 = palette[(idx + 2) % palette.size]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.30f), c2.copy(alpha = 0.25f)))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
