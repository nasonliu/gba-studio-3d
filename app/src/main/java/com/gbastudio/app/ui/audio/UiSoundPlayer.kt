package com.gbastudio.app.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.gbastudio.app.R
import com.gbastudio.app.data.AppPreferences

/**
 * 轻量级掌机交互音效播放器（基于 Android SoundPool，毫秒级低延迟，无额外运行时负担）。
 */
class UiSoundPlayer(
    context: Context,
    private val prefs: AppPreferences
) {
    private val pool: SoundPool
    private val loadedIds = HashSet<Int>()

    private val focusId: Int
    private val confirmId: Int
    private val backId: Int
    private val cartInsertId: Int
    private val favoriteId: Int

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedIds) { loadedIds.add(sampleId) }
            }
        }
        focusId = pool.load(context, R.raw.sfx_focus, 1)
        confirmId = pool.load(context, R.raw.sfx_confirm, 1)
        backId = pool.load(context, R.raw.sfx_back, 1)
        cartInsertId = pool.load(context, R.raw.sfx_cart_insert, 1)
        favoriteId = pool.load(context, R.raw.sfx_favorite, 1)
    }

    fun playFocus() = play(focusId, 0.42f)
    fun playConfirm() = play(confirmId, 0.60f)
    fun playBack() = play(backId, 0.55f)
    fun playCartInsert() = play(cartInsertId, 0.75f)
    fun playFavorite() = play(favoriteId, 0.65f)

    private fun play(soundId: Int, volume: Float) {
        if (!prefs.uiSfxEnabled) return
        val ready = synchronized(loadedIds) { loadedIds.contains(soundId) }
        if (!ready) return
        pool.play(soundId, volume, volume, 1, 0, 1.0f)
    }

    fun release() {
        runCatching { pool.release() }
    }
}
