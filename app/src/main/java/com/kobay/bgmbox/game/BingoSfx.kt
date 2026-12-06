package com.kobay.bgmbox.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.kobay.bgmbox.R
import java.util.concurrent.atomic.AtomicInteger

/**
 * ビンゴ抽選の効果音。
 * ドラムロールは完成サンプルを MediaPlayer でループ、決定音・チックは SoundPool。
 */
object BingoSfx {
    private var app: Context? = null
    private var pool: SoundPool? = null
    private var tick = 0
    private var ding = 0
    private var rollPlayer: MediaPlayer? = null
    private val loaded = AtomicInteger(0)
    private const val NEED = 2

    fun init(context: Context) {
        if (pool != null) return
        app = context.applicationContext
        loaded.set(0)
        val p = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        p.setOnLoadCompleteListener { _, _, status ->
            if (status == 0) loaded.incrementAndGet()
        }
        tick = p.load(context, R.raw.bingo_tick, 1)
        ding = p.load(context, R.raw.bingo_ding, 1)
        pool = p
    }

    fun isReady() = loaded.get() >= NEED && app != null

    fun startRoll() {
        val ctx = app ?: return
        stopRoll()
        runCatching {
            val mp = MediaPlayer.create(ctx, R.raw.bingo_roll) ?: return
            mp.isLooping = true
            mp.setVolume(0.95f, 0.95f)
            mp.start()
            rollPlayer = mp
        }
    }

    fun tick() {
        if (loaded.get() < NEED) return
        pool?.play(tick, 0.18f, 0.18f, 0, 0, 1f)
    }

    fun reveal() {
        stopRoll()
        if (loaded.get() < NEED) return
        pool?.play(ding, 1f, 1f, 2, 0, 1f)
    }

    fun stopRoll() {
        rollPlayer?.runCatching {
            stop()
            release()
        }
        rollPlayer = null
    }
}
