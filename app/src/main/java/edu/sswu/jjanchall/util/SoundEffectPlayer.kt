package edu.sswu.jjanchall.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.annotation.RawRes
import edu.sswu.jjanchall.R

/**
 * 짧은 효과음을 재생해요.
 *
 * SoundPool은 앱 전체에서 하나만 만들어 두고, 처음 쓸 때 음원을 미리 불러와요.
 * 아직 로딩 중일 때 play()가 불리면 로딩이 끝나는 즉시 재생해요.
 * 휴대폰이 무음·진동 모드면 소리를 내지 않아요.
 */
object SoundEffectPlayer {

    enum class Effect(@RawRes val resId: Int) {
        NO_SPEND(R.raw.sfx_no_spend),
        CHALLENGE_SUCCESS(R.raw.sfx_challenge_success)
    }

    private var soundPool: SoundPool? = null
    private val soundIds = mutableMapOf<Effect, Int>()
    private val loadedIds = mutableSetOf<Int>()
    private val pendingIds = mutableSetOf<Int>()

    /** 화면 onCreate에서 불러 두면 첫 재생이 늦어지지 않아요. */
    fun preload(context: Context) {
        ensurePool(context.applicationContext)
    }

    fun play(context: Context, effect: Effect) {
        val appContext = context.applicationContext
        if (!canMakeSound(appContext)) return

        val pool = ensurePool(appContext)
        val soundId = soundIds[effect] ?: return

        if (soundId in loadedIds) {
            pool.play(soundId, VOLUME, VOLUME, 1, 0, 1f)
        } else {
            pendingIds += soundId
        }
    }

    private fun ensurePool(context: Context): SoundPool {
        soundPool?.let { return it }

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val pool = SoundPool.Builder()
            .setMaxStreams(2)
            .setAudioAttributes(attributes)
            .build()

        pool.setOnLoadCompleteListener { loadedPool, soundId, status ->
            if (status != 0) return@setOnLoadCompleteListener
            loadedIds += soundId
            if (pendingIds.remove(soundId)) {
                loadedPool.play(soundId, VOLUME, VOLUME, 1, 0, 1f)
            }
        }

        Effect.entries.forEach { effect ->
            soundIds[effect] = pool.load(context, effect.resId, 1)
        }

        soundPool = pool
        return pool
    }

    private fun canMakeSound(context: Context): Boolean {
        val audioManager =
            context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return false
        return audioManager.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    private const val VOLUME = 0.8f
}
