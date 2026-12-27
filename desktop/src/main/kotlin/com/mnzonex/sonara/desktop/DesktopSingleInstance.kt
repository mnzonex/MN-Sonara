package com.mnzonex.sonara.desktop

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.channels.OverlappingFileLockException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.TRUNCATE_EXISTING
import java.nio.file.StandardOpenOption.WRITE
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread

/**
 * Keeps one Sonara process alive and forwards later launches to it.
 *
 * The OS file lock is the source of truth; the loopback socket only carries
 * an activation request and never accepts arbitrary remote connections.
 */
internal class DesktopSingleInstance private constructor(
    private val portFile: Path,
    private val channel: FileChannel,
    private val fileLock: FileLock,
    private val server: ServerSocket
) : AutoCloseable {
    private val closed = AtomicBoolean(false)
    private val pendingActivation = AtomicBoolean(false)
    private val activationHandler = AtomicReference<(() -> Unit)?>(null)

    val isPrimary: Boolean = true

    init {
        Files.writeString(
            portFile,
            server.localPort.toString(),
            CREATE,
            TRUNCATE_EXISTING,
            WRITE
        )
        thread(name = "sonara-instance-activation", isDaemon = true) {
            while (!closed.get()) {
                try {
                    server.accept().use { client ->
                        client.soTimeout = 1_500
                        val command = BufferedReader(InputStreamReader(client.getInputStream(), Charsets.UTF_8)).readLine()
                        if (command == ACTIVATE_COMMAND) {
                            val handler = activationHandler.get()
                            if (handler != null) handler() else pendingActivation.set(true)
                        }
                    }
                } catch (_: Exception) {
                    if (!closed.get()) Thread.sleep(100)
                }
            }
        }
    }

    fun setActivationHandler(handler: () -> Unit) {
        activationHandler.set(handler)
        if (pendingActivation.getAndSet(false)) handler()
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        runCatching { server.close() }
        runCatching {
            if (Files.exists(portFile) && Files.readString(portFile).trim() == server.localPort.toString()) {
                Files.deleteIfExists(portFile)
            }
        }
        runCatching { fileLock.release() }
        runCatching { channel.close() }
    }

    companion object {
        private const val ACTIVATE_COMMAND = "ACTIVATE"
        private const val CONNECT_TIMEOUT_MS = 350

        /**
         * Returns the primary instance or null after activating an existing one.
         */
        fun acquire(appDataDirectory: Path): DesktopSingleInstance? {
            Files.createDirectories(appDataDirectory)
            val lockPath = appDataDirectory.resolve("instance.lock")
            val portFile = appDataDirectory.resolve("instance.port")
            val channel = FileChannel.open(lockPath, CREATE, WRITE)
            val fileLock = try {
                channel.tryLock()
            } catch (_: OverlappingFileLockException) {
                null
            }

            if (fileLock == null) {
                channel.close()
                forwardActivation(portFile)
                return null
            }

            try {
                val server = ServerSocket().apply {
                    reuseAddress = false
                    bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 8)
                }
                return DesktopSingleInstance(portFile, channel, fileLock, server)
            } catch (error: Throwable) {
                runCatching { fileLock.release() }
                runCatching { channel.close() }
                throw error
            }
        }

        private fun forwardActivation(portFile: Path) {
            repeat(24) {
                val port = runCatching { Files.readString(portFile).trim().toInt() }.getOrNull()
                if (port != null && port in 1..65535) {
                    val delivered = runCatching {
                        Socket().use { socket ->
                            socket.connect(
                                InetSocketAddress(InetAddress.getByName("127.0.0.1"), port),
                                CONNECT_TIMEOUT_MS
                            )
                            socket.getOutputStream().apply {
                                write("$ACTIVATE_COMMAND\n".toByteArray(Charsets.UTF_8))
                                flush()
                            }
                        }
                    }.isSuccess
                    if (delivered) return
                }
                Thread.sleep(100)
            }
        }
    }
}
