package com.mnzonex.sonara.desktop

import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinUser
import kotlin.concurrent.thread

/** Keyboard media keys, also while the app is in the tray (Windows only). */
internal fun listenForMediaKeys(model: DesktopAppModel) {
    if (!System.getProperty("os.name").startsWith("Windows")) return
    thread(isDaemon = true, name = "media-keys") {
        listOf(0xB3, 0xB0, 0xB1).forEachIndexed { i, key -> User32.INSTANCE.RegisterHotKey(null, i + 1, 0, key) }
        val message = WinUser.MSG()
        while (User32.INSTANCE.GetMessage(message, null, 0, 0) > 0) {
            if (message.message == WinUser.WM_HOTKEY) when (message.wParam.toInt()) {
                1 -> model.togglePlayback()
                2 -> model.next()
                3 -> model.previous()
            }
        }
    }
}
