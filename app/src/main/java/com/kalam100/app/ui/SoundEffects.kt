package com.kalam100.app.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.kalam100.app.R

/**
 * Fully offline, low-latency sound effects powered by bundled synthesized WAV assets
 * and Android [SoundPool]. Respects both the in-app Sound effects toggle and the
 * device silent/vibrate ringer mode. Zero internet, zero new permissions.
 */
class SoundEffects(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val soundPool: SoundPool?

    private val idCoin: Int
    private val idPair: Int
    private val idMilestone: Int
    private val idComplete: Int
    private val idTap: Int
    private val idUndo: Int
    private val idPotThud: Int
    private val idPotFill: Int

    @Volatile
    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = runCatching {
            SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
        }.getOrNull()

        idCoin = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_coin, 1) }.getOrDefault(0) } ?: 0
        idPair = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_pair, 1) }.getOrDefault(0) } ?: 0
        idMilestone = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_milestone, 1) }.getOrDefault(0) } ?: 0
        idComplete = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_complete, 1) }.getOrDefault(0) } ?: 0
        idTap = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_tap, 1) }.getOrDefault(0) } ?: 0
        idUndo = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_undo, 1) }.getOrDefault(0) } ?: 0
        idPotThud = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_pot_thud, 1) }.getOrDefault(0) } ?: 0
        idPotFill = soundPool?.let { runCatching { it.load(appContext, R.raw.sfx_pot_fill, 1) }.getOrDefault(0) } ?: 0
    }

    private fun canPlay(): Boolean {
        if (!enabled || soundPool == null) return false
        val mode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return mode == AudioManager.RINGER_MODE_NORMAL
    }

    private fun play(soundId: Int, volume: Float, rate: Float = 1f) {
        if (soundId == 0 || !canPlay()) return
        runCatching {
            soundPool?.play(soundId, volume, volume, 1, 0, rate)
        }
    }

    fun playCoin() = play(idCoin, 0.44f, 1.0f)
    fun playPairComplete() = play(idPair, 0.50f, 1.0f)
    fun playMilestone() = play(idMilestone, 0.54f, 1.0f)
    fun playGoalComplete() = play(idComplete, 0.58f, 1.0f)
    fun playTap() = play(idTap, 0.16f, 1.0f)
    fun playUndo() = play(idUndo, 0.34f, 1.0f)
    fun playPotThud() = play(idPotThud, 0.46f, 1.0f)
    fun playPotFill() = play(idPotFill, 0.42f, 1.0f)

    fun release() {
        runCatching { soundPool?.release() }
    }
}
