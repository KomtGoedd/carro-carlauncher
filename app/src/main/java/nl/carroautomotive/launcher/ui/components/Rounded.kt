package nl.carroautomotive.launcher.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/*
 * Afronden zonder Modifier.clip.
 *
 * Op headunits met een PowerVR-GPU (Android 9, Skia) maakt elke afgeronde clip per beeld een
 * masker in een aparte tekenlaag. Gemeten op een Podofo: 125 ms per beeld met clips, 15 ms zonder.
 * Daarom tekenen we vormen als vulling (background(kleur, vorm)), afbeeldingen als vulling van de
 * vorm ([RoundedImage]) en inhoud tot aan de rand in een eigen laag met gemaskeerde hoeken
 * ([roundedLayer]). RoundedTest bewaakt dat er geen clip() terugkomt.
 */

/** Schaal en verschuiving om een bron vullend (ContentScale.Crop) en gecentreerd in een vlak te zetten. */
data class CropFit(val scale: Float, val dx: Float, val dy: Float) {
    companion object {
        fun of(srcW: Int, srcH: Int, dstW: Float, dstH: Float): CropFit {
            if (srcW <= 0 || srcH <= 0) return CropFit(1f, 0f, 0f)
            val s = maxOf(dstW / srcW, dstH / srcH)
            return CropFit(s, (dstW - srcW * s) / 2f, (dstH - srcH * s) / 2f)
        }
    }
}

/** Afbeelding vullend in [shape] getekend, als vulling van de vorm in plaats van met een clip. */
@Composable
fun RoundedImage(bitmap: ImageBitmap, shape: Shape, modifier: Modifier = Modifier, contentDescription: String? = null, alpha: Float = 1f) {
    Spacer(
        modifier
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .drawWithCache {
                val shader = ImageShader(bitmap, TileMode.Clamp, TileMode.Clamp)
                val fit = CropFit.of(bitmap.width, bitmap.height, size.width, size.height)
                shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(fit.scale, fit.scale); postTranslate(fit.dx, fit.dy) })
                val brush = ShaderBrush(shader)
                val outline = shape.createOutline(size, layoutDirection, this)
                onDrawBehind { drawOutline(outline, brush, alpha) }
            },
    )
}

/**
 * Inhoud die tot aan de rand tekent (kaart, hoes-achtergrond) in een eigen laag, met de hoeken buiten
 * [shape] weggemaskeerd. De laag wordt alleen opnieuw getekend als de inhoud verandert.
 */
fun Modifier.roundedLayer(shape: Shape): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val corners = Path().apply {
            addRect(Rect(Offset.Zero, size))
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Generic -> addPath(outline.path)
            }
            fillType = PathFillType.EvenOdd
        }
        onDrawWithContent {
            drawContent()
            drawPath(corners, Color.Black, blendMode = BlendMode.DstOut)
        }
    }
