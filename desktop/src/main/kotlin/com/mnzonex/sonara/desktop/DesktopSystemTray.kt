package com.mnzonex.sonara.desktop

import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.Image
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.RenderingHints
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

        val image = loadTrayImage()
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
            addMouseListener(object : java.awt.event.MouseAdapter() {
                override fun mouseClicked(e: java.awt.event.MouseEvent) {
                    if (e.button == java.awt.event.MouseEvent.BUTTON1) onOpen()
                }
            })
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

    private fun loadTrayImage(): Image {
        val source = DesktopSystemTray::class.java.getResourceAsStream("/branding/sonara.png")
        val loaded = source?.use { runCatching { ImageIO.read(it) }.getOrNull() }
        if (loaded != null) return loaded.getScaledInstance(32, 32, Image.SCALE_SMOOTH)

        // Never make closing the main window depend on an optional PNG resource.
        val fallback = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)
        val graphics: Graphics2D = fallback.createGraphics()
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            graphics.color = Color(139, 92, 246)
            graphics.fillRoundRect(1, 1, 30, 30, 10, 10)
            graphics.color = Color(255, 255, 255)
            graphics.font = Font("SansSerif", Font.BOLD, 20)
            graphics.drawString("S", 8, 24)
        } finally {
            graphics.dispose()
        }
        return fallback
    }
}
