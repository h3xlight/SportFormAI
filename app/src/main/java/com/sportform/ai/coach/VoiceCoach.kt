package com.sportform.ai.coach

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Debounced Text-To-Speech voice coach that announces rep counts and corrective form cues
 * without spamming the speaker on every camera frame.
 */
class VoiceCoach(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var enabled = true
    private var lastSpokenText = ""
    private var lastSpokenMs = 0L

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setSpeechRate(1.08f)
            ready = true
        }
    }

    fun setEnabled(isEnabled: Boolean) {
        enabled = isEnabled
        if (!isEnabled) tts?.stop()
    }

    fun speak(text: String, force: Boolean = false, minCooldownMs: Long = 2600L) {
        if (!enabled || !ready || text.isBlank()) return
        val now = System.currentTimeMillis()
        if (!force && text == lastSpokenText && now - lastSpokenMs < minCooldownMs * 2) return
        if (!force && now - lastSpokenMs < minCooldownMs) return

        lastSpokenText = text
        lastSpokenMs = now
        val mode = if (force) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        tts?.speak(text, mode, null, "cue_$now")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
