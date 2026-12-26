package com.taigashinohara.otonalevel100

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper

/**
 * BGMはアプリの音がオンで、端末が通常かバイブのときだけ鳴らす。
 * そのうえで、スマホがすでに音楽を流しているときは鳴らさない（聴いている音楽の上に重ねない）。
 */
object MusicPolicy {
    fun allows(ringerMode: Int, otherMusicPlaying: Boolean, enabled: Boolean): Boolean =
        enabled && ringerMode != AudioManager.RINGER_MODE_SILENT && !otherMusicPlaying

    fun allowsMusic(context: Context): Boolean = try {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audio != null && allows(audio.ringerMode, audio.isMusicActive, SoundPolicy.isEnabled(context))
    } catch (e: Exception) {
        false
    }
}

/**
 * 園のワルツ（docs/SOUND.md「BGM」）。アプリが前面にある間だけ64秒のループを流す。
 * 音声フォーカスは取らない。開くたびに小さくフェードインし、離れたら止める。
 */
object Music {
    /** 正解のチャイムがBGMより一段上に聞こえる音量。 */
    const val VOLUME = 0.2f
    private const val FADE_MS = 800L
    private const val FADE_STEPS = 16
    private const val RECHECK_MS = 500L
    private const val RECHECKS = 6

    internal var player: MediaPlayer? = null
        private set
    private var prepared = false
    private var wanted = false
    private var fadeStep = 0
    private var recheck: Runnable? = null
    private val main = Handler(Looper.getMainLooper())
    private val fadeIn = object : Runnable {
        override fun run() {
            val p = player ?: return
            fadeStep++
            val v = VOLUME * fadeStep / FADE_STEPS
            p.setVolume(v, v)
            if (fadeStep < FADE_STEPS) main.postDelayed(this, FADE_MS / FADE_STEPS)
        }
    }

    /** アプリが前面に来たとき。鳴らせない状況なら何もしない。 */
    fun start(context: Context) = start(context, RECHECKS)

    /**
     * 音を出すアプリから切り替えた直後は、相手の音が止まりきっていないことがある。
     * 鳴らせないときも3秒だけ確かめ直し、それでも流れていれば聴いている音楽とみなして鳴らさない。
     */
    private fun start(context: Context, rechecks: Int) {
        cancelRecheck()
        if (wanted) return
        if (!MusicPolicy.allowsMusic(context)) {
            if (rechecks > 0 && SoundPolicy.allowsSound(context)) {
                val app = context.applicationContext
                recheck = Runnable { start(app, rechecks - 1) }.also { main.postDelayed(it, RECHECK_MS) }
            }
            return
        }
        wanted = true
        val p = player ?: create(context.applicationContext) ?: run { wanted = false; return }
        if (prepared) play(p)
    }

    private fun cancelRecheck() {
        recheck?.let(main::removeCallbacks)
        recheck = null
    }

    /** 開いている間に着信モードが変わったとき。サイレントなら止め、バイブか通常モードに戻れば続きから流す。 */
    fun followRinger(context: Context) {
        if (SoundPolicy.allowsSound(context)) start(context) else {
            pause()
            Sounds.stop()
        }
    }

    /** アプリを離れたとき。位置は残し、次に開いたら続きから流す。 */
    fun pause() {
        wanted = false
        cancelRecheck()
        main.removeCallbacks(fadeIn)
        try {
            player?.takeIf { prepared && it.isPlaying }?.pause()
        } catch (e: Exception) {
            // Best effort only.
        }
    }

    fun release() {
        pause()
        player?.release()
        player = null
        prepared = false
    }

    private fun create(app: Context): MediaPlayer? = try {
        val afd = app.resources.openRawResourceFd(R.raw.bgm_park_waltz)
        MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
            )
            afd.use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            isLooping = true
            setVolume(0f, 0f)
            setOnPreparedListener { mp ->
                if (mp !== player) return@setOnPreparedListener
                prepared = true
                if (wanted && SoundPolicy.allowsSound(app)) play(mp) else wanted = false
            }
            setOnErrorListener { mp, _, _ ->
                if (mp === player) {
                    main.removeCallbacks(fadeIn)
                    player = null
                    prepared = false
                    wanted = false
                }
                mp.release()
                true
            }
            player = this
            prepareAsync()
        }
    } catch (e: Exception) {
        player = null
        prepared = false
        null
    }

    private fun play(p: MediaPlayer) {
        try {
            main.removeCallbacks(fadeIn)
            fadeStep = 0
            p.setVolume(0f, 0f)
            p.start()
            main.post(fadeIn)
        } catch (e: Exception) {
            // Best effort only.
        }
    }
}
