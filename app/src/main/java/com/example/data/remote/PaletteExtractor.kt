package com.example.data.remote

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PaletteExtractor {
    suspend fun extractColors(
        context: Context,
        imageUrl: String?,
        fallbackPrimary: Color,
        fallbackSecondary: Color
    ): Pair<Color, Color> = withContext(Dispatchers.IO) {
        if (imageUrl.isNullOrBlank()) return@withContext fallbackPrimary to fallbackSecondary
        try {
            val request = ImageRequest.Builder(context)
                .data(imageUrl)
                .allowHardware(false)
                .size(160)
                .build()
            val result = context.imageLoader.execute(request)
            val bitmap = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap
                ?: return@withContext fallbackPrimary to fallbackSecondary
            val palette = Palette.from(bitmap).generate()
            val primaryInt = palette.vibrantSwatch?.rgb
                ?: palette.lightVibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
            val secondaryInt = palette.mutedSwatch?.rgb
                ?: palette.darkVibrantSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
            val pColor = primaryInt?.let { Color(it) } ?: fallbackPrimary
            val sColor = secondaryInt?.let { Color(it) } ?: fallbackSecondary
            pColor to sColor
        } catch (_: Exception) {
            fallbackPrimary to fallbackSecondary
        }
    }
}
