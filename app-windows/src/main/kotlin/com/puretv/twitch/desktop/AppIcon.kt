package com.puretv.twitch.desktop

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/** The desktop launcher artwork at window size. */
fun createAppIcon(): BitmapPainter = loadIcon("app-icon.png")

/** The desktop launcher artwork at tray size. */
fun createTrayIcon(): BitmapPainter = loadIcon("tray-icon.png")

private fun loadIcon(name: String): BitmapPainter {
    val image = runCatching {
        Thread.currentThread().contextClassLoader.getResourceAsStream(name)!!.use { ImageIO.read(it) }
    }.getOrNull() ?: BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)
    return BitmapPainter(image.toComposeImageBitmap())
}
