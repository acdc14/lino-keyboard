package io.github.acdc14.lino.ime

import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/** Tells when an audio output is connected or gone, from [start] to [stop] (typing/R10). Which one isn't kept. */
internal interface AudioOutputs {
    fun start(onChange: () -> Unit)

    fun stop()
}

internal class AndroidAudioOutputs(private val audio: AudioManager?) : AudioOutputs {
    private var callback: AudioDeviceCallback? = null

    override fun start(onChange: () -> Unit) {
        if (callback != null) return
        callback =
            object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = onChange()

                override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = onChange()
            }.also { audio?.registerAudioDeviceCallback(it, Handler(Looper.getMainLooper())) }
    }

    override fun stop() {
        callback?.let { audio?.unregisterAudioDeviceCallback(it) }
        callback = null
    }
}
