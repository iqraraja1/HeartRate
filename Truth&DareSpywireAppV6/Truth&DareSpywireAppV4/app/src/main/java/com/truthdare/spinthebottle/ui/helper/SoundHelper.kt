package com.truthdare.spinthebottle.ui.helper

import android.content.Context
import android.media.MediaPlayer
import android.media.SoundPool
import android.util.Log
import com.truthdare.spinthebottle.R

object SoundHelper {

    private const val TAG = "SoundHelper"

    private const val PREFS_NAME = "sound_prefs"
    private const val KEY_MUSIC_ENABLED = "music_enabled"

    private var bgMusic: MediaPlayer? = null
    private var isMusicOn: Boolean = true

    private var soundPool: SoundPool? = null
    private var clickSoundId: Int = 0

    private var spinSound: MediaPlayer? = null

    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized) return

        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        isMusicOn = prefs.getBoolean(KEY_MUSIC_ENABLED, true)

        try {
            Log.d(TAG, "Creating background music...")
            bgMusic = try {
                MediaPlayer.create(appContext, R.raw.background_music_11)?.apply {
                    isLooping = true
                    setVolume(0.5f, 0.5f)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create background music", e)
                null
            }

            spinSound = try {
                MediaPlayer.create(appContext, R.raw.wheel_bicycle)?.apply {
                    setVolume(0.8f, 0.8f)
                    Log.d(TAG, "Spin sound created successfully")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to create spin sound", e)
                null
            }

            initSoundEffects(appContext)

            if (isMusicOn && bgMusic != null) {
                bgMusic?.start()
                Log.d(TAG, "Starting background music")
            }

            isInitialized = true
            Log.d(TAG, getMusicDebugInfo())

        } catch (e: Exception) {
            Log.e(TAG, "CRITICAL ERROR during initialization", e)
        }
    }

    fun startBackgroundMusic() {
        try {
            if (!isMusicOn || bgMusic == null || bgMusic?.isPlaying == true) return
            bgMusic?.start()
            Log.d(TAG, "Music STARTED - isPlaying: ${bgMusic?.isPlaying}")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting music", e)
        }
    }

    fun pauseBackgroundMusic() {
        try {
            if (bgMusic?.isPlaying == true) {
                bgMusic?.pause()
                Log.d(TAG, "Music paused")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error pausing music", e)
        }
    }

    fun resumeBackgroundMusic() {
        try {
            if (isMusicOn && bgMusic?.isPlaying == false) {
                bgMusic?.start()
                Log.d(TAG, "Music resumed")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error resuming music", e)
        }
    }

    fun stopBackgroundMusic() {
        try {
            bgMusic?.stop()
            bgMusic?.release()
            bgMusic = null
            Log.d(TAG, "Music stopped and released")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping music", e)
        }
    }

    fun toggleBackgroundMusic() {
        setMusicEnabled(!isMusicOn)
    }

    fun isMusicPlaying(): Boolean = bgMusic?.isPlaying == true

    fun isMusicEnabled(): Boolean = isMusicOn

    fun initSoundEffects(context: Context) {
        try {
            if (soundPool == null) {
                soundPool = SoundPool.Builder().setMaxStreams(5).build()
//                clickSoundId = soundPool!!.load(context, R.raw.button_click, 1)
                Log.d(TAG, "Sound effects initialized")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing sound effects", e)
        }
    }

    fun setMusicEnabled(enabled: Boolean, context: Context? = null) {
        isMusicOn = enabled

        // Save preference
        context?.let {
            val prefs = it.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putBoolean(KEY_MUSIC_ENABLED, enabled).apply()
        }

        if (enabled) bgMusic?.start() else bgMusic?.pause()
        Log.d(TAG, "Music ${if (enabled) "enabled" else "disabled"}")
    }

    fun playClickSound() {
        try {
            if (!isMusicOn) return
            soundPool?.play(clickSoundId, 1f, 1f, 1, 0, 1f)
            Log.d(TAG, "Click sound played")
        } catch (e: Exception) {
            Log.e(TAG, "Error playing click sound", e)
        }
    }

    fun playSpinSound() {
        try {
            if (!isMusicOn || spinSound == null) return

            if (spinSound?.isPlaying == true) {
                spinSound?.pause()
                spinSound?.seekTo(0)
            }

            bgMusic?.setVolume(0.2f, 0.2f)
            spinSound?.start()

        } catch (e: Exception) {
            Log.e(TAG, "Error playing spin sound", e)
            bgMusic?.setVolume(0.5f, 0.5f)
        }
    }

    fun stopSpinSound() {
        try {
            if (spinSound?.isPlaying == true) {
                spinSound?.pause()
                spinSound?.seekTo(0)
            }

            bgMusic?.setVolume(0.5f, 0.5f)

            if (isMusicOn && bgMusic?.isPlaying == false) {
                bgMusic?.start()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error stopping spin sound", e)
        }
    }

    fun getMusicDebugInfo(): String {
        return """
        ┌─────────────────────────────────
        │ SOUND SYSTEM STATUS
        ├─────────────────────────────────
        │ Initialized: $isInitialized
        │ Music Enabled: $isMusicOn
        │ 
        │ BACKGROUND MUSIC:
        │   - Exists: ${bgMusic != null}
        │   - Playing: ${bgMusic?.isPlaying}
        │   - Looping: ${bgMusic?.isLooping}
        │ 
        │ SPIN SOUND:
        │   - Exists: ${spinSound != null}
        │   - Playing: ${spinSound?.isPlaying}
        │ 
        │ SOUND POOL:
        │   - Exists: ${soundPool != null}
        └─────────────────────────────────
        """.trimIndent()
    }

    fun release() {
        try {
            bgMusic?.release()
            bgMusic = null

            soundPool?.release()
            soundPool = null

            spinSound?.release()
            spinSound = null

            isInitialized = false
            Log.d(TAG, "All audio resources released")
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing resources", e)
        }
    }
}



