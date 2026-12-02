package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ProjectThumbnailGenerator
import com.example.ui.theme.LocalWebForgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TemplateThumbnailImage(
    templateId: String,
    title: String,
    html: String,
    accentHex: Long,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val ext = LocalWebForgeColors.current
    var bitmap by remember(templateId) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(templateId) {
        val existingPath = withContext(Dispatchers.IO) {
            ProjectThumbnailGenerator.existingTemplateThumbnailPath(context, templateId)
        }
        if (existingPath != null) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(existingPath) }.getOrNull()
            }
            if (bitmap != null) return@LaunchedEffect
        }
        val rendered = ProjectThumbnailGenerator.renderTemplateThumbnail(context, templateId, html)
        if (rendered != null) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(rendered.absolutePath) }.getOrNull()
            }
        }
    }

    val accent = Color(accentHex)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, ext.cardBorder),
        modifier = modifier,
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = 0.88f),
                                accent.copy(alpha = 0.35f),
                            ),
                        ),
                    )
                    .padding(6.dp),
            ) {
                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(2.dp)),
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(3.dp)
                            .background(Color.White.copy(alpha = 0.45f), RoundedCornerShape(2.dp)),
                    )
                }
                Text(
                    text = title.take(1).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
    }
}
