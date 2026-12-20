package ru.mesh.expressive

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Color
import java.awt.Dimension
import java.awt.RenderingHints
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JOptionPane

private fun loadWindowIcons(): List<BufferedImage> {
    val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("icon.png")
        ?: object {}.javaClass.getResourceAsStream("/icon.png")
        ?: return emptyList()
    val base = stream.use { ImageIO.read(it) } ?: return emptyList()
    val sizes = listOf(16, 20, 24, 32, 48, 64, 128, 256)
    return sizes.map { size ->
        val scaled = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = scaled.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.drawImage(base, 0, 0, size, size, null)
        } finally {
            g.dispose()
        }
        scaled
    }
}

private fun logStartupError(throwable: Throwable) {
    runCatching {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        val baseDir = if (os.contains("win")) {
            val localAppData = System.getenv("LOCALAPPDATA")
            if (!localAppData.isNullOrBlank()) {
                File(localAppData, "MeshExpressive")
            } else {
                File(System.getProperty("user.home"), "AppData/Local/MeshExpressive")
            }
        } else {
            File(System.getProperty("user.home"), ".cache/mesh-expressive")
        }
        baseDir.mkdirs()
        File(baseDir, "startup_error.log").writeText(throwable.stackTraceToString())
    }
}

fun main() {
    Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
        logStartupError(throwable)
        throwable.printStackTrace()
    }

    System.setProperty("sun.awt.noerasebackground", "true")
    System.setProperty("skiko.vsync.enabled", "false")

    try {
        application {
            val windowIcons = remember { runCatching { loadWindowIcons() }.getOrDefault(emptyList()) }
            val windowIconPainter = remember(windowIcons) {
                windowIcons.lastOrNull()?.let { BitmapPainter(it.toComposeImageBitmap()) }
            }
            Window(
                onCloseRequest = ::exitApplication,
                title = "Дневник МЭШ Expressive",
                icon = windowIconPainter,
                resizable = true,
                state = rememberWindowState(width = 1180.dp, height = 800.dp)
            ) {
                LaunchedEffect(window, windowIcons) {
                    runCatching {
                        if (windowIcons.isNotEmpty()) {
                            window.iconImages = windowIcons
                        }
                        window.isResizable = true
                        window.minimumSize = Dimension(380, 520)
                        window.maximumSize = null
                        val darkBg = Color(0x14, 0x15, 0x18)
                        window.background = darkBg
                        window.rootPane?.background = darkBg
                        window.contentPane.background = darkBg
                        window.addComponentListener(object : ComponentAdapter() {
                            override fun componentResized(e: ComponentEvent?) {
                                window.rootPane?.revalidate()
                                window.contentPane.revalidate()
                                window.repaint()
                            }
                        })
                    }
                }
                App()
            }
        }
    } catch (t: Throwable) {
        logStartupError(t)
        t.printStackTrace()
        runCatching {
            JOptionPane.showMessageDialog(
                null,
                "Ошибка запуска: ${t.message ?: t::class.simpleName}\nЛог сохранён в startup_error.log",
                "Дневник МЭШ Expressive",
                JOptionPane.ERROR_MESSAGE
            )
        }
    }
}
