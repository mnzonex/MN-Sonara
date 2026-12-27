package com.mnzonex.sonara.desktop

import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.ActionListener
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/** Windows notification-area controls for background playback. */
internal class DesktopSystemTray(
    private val model: DesktopAppModel,
    private val onOpen: () -> Unit,
    private val onQuit: () -> Unit
) : AutoCloseable {
    @Volatile
    private var trayIcon: TrayIcon? = null

    @Synchronized
    fun install(): Boolean {
        if (trayIcon != null) return true
        if (!SystemTray.isSupported()) return false

        val image = loadTrayImage() ?: return false
        val menu = PopupMenu()
        fun item(label: String, action: () -> Unit) {
            menu.add(MenuItem(label).apply {
                addActionListener(ActionListener { action() })
            })
        }

        item("Open MN Sonara", onOpen)
        menu.addSeparator()
        item("Previous track", model::previous)
        item("Play / Pause", model::togglePlayback)
        item("Next track", model::next)
        menu.addSeparator()
        item("Exit MN Sonara") {
            close()
            onQuit()
        }

        val icon = TrayIcon(image, "MN Sonara", menu).apply {
            isImageAutoSize = true
            addActionListener { onOpen() }
        }
        return runCatching {
            SystemTray.getSystemTray().add(icon)
            trayIcon = icon
            true
        }.getOrDefault(false)
    }

    @Synchronized
    override fun close() {
        trayIcon?.let { icon ->
            runCatching { SystemTray.getSystemTray().remove(icon) }
        }
        trayIcon = null
    }

    private fun loadTrayImage(): Image? {
        val source = DesktopSystemTray::class.java.getResourceAsStream("/branding/sonara_brandmark.png")
            ?: return null
        val image: BufferedImage = source.use { ImageIO.read(it) } ?: return null
        return image.getScaledInstance(32, 32, Image.SCALE_SMOOTH)
    }
}
