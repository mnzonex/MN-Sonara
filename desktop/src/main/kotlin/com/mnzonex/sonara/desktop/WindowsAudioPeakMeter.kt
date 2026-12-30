package com.mnzonex.sonara.desktop

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Guid
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.ptr.PointerByReference
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reads the Windows default render endpoint's live peak meter.
 *
 * This reads only the OS-provided scalar output level. It does not capture, store, or
 * reroute audio samples, and it does not create another VLC decoder or audio stream.
 */
internal class WindowsAudioPeakMeter : AutoCloseable {
    private val enabled = AtomicBoolean(false)
    private val activeViews = java.util.concurrent.atomic.AtomicInteger(0)
    private val closed = AtomicBoolean(false)
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "MN-Sonara-AudioPeakMeter").apply { isDaemon = true }
    }

    private val mutablePeak = MutableStateFlow(0f)
    val peak: StateFlow<Float> = mutablePeak.asStateFlow()

    private val mutableAvailable = MutableStateFlow(false)
    val available: StateFlow<Boolean> = mutableAvailable.asStateFlow()

    private var comInitialized = false
    private var meterPointer: Pointer? = null
    private var peakBuffer: Memory? = null
    private var pollTask: ScheduledFuture<*>? = null

    init {
        if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            executor.execute(::initializeOnMeterThread)
        }
    }

    fun acquire() {
        if (activeViews.incrementAndGet() == 1) setEnabled(true)
    }

    fun release() {
        val remaining = activeViews.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
        if (remaining == 0) setEnabled(false)
    }
    fun setEnabled(value: Boolean) {
        enabled.set(value)
        if (!value) mutablePeak.value = 0f
    }

    private fun initializeOnMeterThread() {
        try {
            val initResult = Ole32.INSTANCE.CoInitializeEx(Pointer.NULL, Ole32.COINIT_MULTITHREADED).toInt()
            if (initResult < 0) return
            comInitialized = true

            val enumeratorRef = PointerByReference()
            val createResult = Ole32.INSTANCE.CoCreateInstance(
                Guid.CLSID(MM_DEVICE_ENUMERATOR_CLSID),
                Pointer.NULL,
                CLSCTX_INPROC_SERVER,
                Guid.IID(MM_DEVICE_ENUMERATOR_IID),
                enumeratorRef
            ).toInt()
            if (createResult < 0) return

            val enumerator = enumeratorRef.value ?: return
            val deviceRef = PointerByReference()
            val endpointResult = vtable(enumerator, 4).invokeInt(
                arrayOf(enumerator, DATA_FLOW_RENDER, ROLE_MULTIMEDIA, deviceRef)
            )
            release(enumerator)
            if (endpointResult < 0) return

            val device = deviceRef.value ?: return
            val meterRef = PointerByReference()
            val activateResult = vtable(device, 3).invokeInt(
                arrayOf(device, Guid.IID(AUDIO_METER_IID), CLSCTX_ALL, Pointer.NULL, meterRef)
            )
            release(device)
            if (activateResult < 0) return

            meterPointer = meterRef.value ?: return
            peakBuffer = Memory(java.lang.Float.BYTES.toLong())
            mutableAvailable.value = true
            pollTask = executor.scheduleAtFixedRate(::readPeak, 0, SAMPLE_INTERVAL_MS, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            mutableAvailable.value = false
            mutablePeak.value = 0f
            release(meterPointer)
            meterPointer = null
            peakBuffer?.close()
            peakBuffer = null
            if (comInitialized) {
                runCatching { Ole32.INSTANCE.CoUninitialize() }
                comInitialized = false
            }
        }
    }

    private fun readPeak() {
        if (closed.get() || !enabled.get()) {
            mutablePeak.value = 0f
            return
        }
        val meter = meterPointer ?: return
        val buffer = peakBuffer ?: return
        runCatching {
            val result = vtable(meter, 3).invokeInt(arrayOf(meter, buffer))
            if (result >= 0) {
                mutablePeak.value = buffer.getFloat(0).coerceIn(0f, 1f)
            } else {
                mutablePeak.value = 0f
            }
        }.onFailure {
            mutablePeak.value = 0f
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        enabled.set(false)
        runCatching {
            executor.execute {
                pollTask?.cancel(false)
                pollTask = null
                mutablePeak.value = 0f
                mutableAvailable.value = false
                release(meterPointer)
                meterPointer = null
                peakBuffer?.close()
                peakBuffer = null
                if (comInitialized) {
                    runCatching { Ole32.INSTANCE.CoUninitialize() }
                    comInitialized = false
                }
            }
        }
        executor.shutdown()
    }

    private fun vtable(instance: Pointer, index: Int): Function {
        val table = requireNotNull(instance.getPointer(0)) { "COM interface has no vtable." }
        val address = requireNotNull(table.getPointer(index.toLong() * Native.POINTER_SIZE)) {
            "COM vtable method is missing."
        }
        return Function.getFunction(address)
    }

    private fun release(instance: Pointer?) {
        if (instance == null) return
        runCatching { vtable(instance, 2).invokeInt(arrayOf(instance)) }
    }

    private companion object {
        private const val MM_DEVICE_ENUMERATOR_CLSID = "BCDE0395-E52F-467C-8E3D-C4579291692E"
        private const val MM_DEVICE_ENUMERATOR_IID = "A95664D2-9614-4F35-A746-DE8DB63617E6"
        private const val AUDIO_METER_IID = "C02216F6-8C67-4B5B-9D00-D008E73E0064"
        private const val CLSCTX_INPROC_SERVER = 1
        private const val CLSCTX_ALL = 23
        private const val DATA_FLOW_RENDER = 0
        private const val ROLE_MULTIMEDIA = 1
        private const val SAMPLE_INTERVAL_MS = 32L
    }
}

