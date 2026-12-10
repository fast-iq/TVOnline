package com.example.tvapp.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.view.KeyEvent
import com.example.tvapp.R
import com.example.tvapp.data.LimeHdClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Картинка-в-картинке плеера: какие клавиши подавляются в PiP-окне и что
 * происходит при уходе домой без запущенного воспроизведения.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerActivityPipTest {

    private var previousBaseUrl = ""

    @Before
    fun setUp() {
        previousBaseUrl = LimeHdClient.baseUrl
        LimeHdClient.baseUrl = "http://127.0.0.1:9/"
    }

    @After
    fun cleanUp() {
        LimeHdClient.baseUrl = previousBaseUrl
    }

    /** onCreate не вызываем: живая инициализация ExoPlayer здесь не нужна. */
    private fun activity(): PlayerActivity = Robolectric.buildActivity(PlayerActivity::class.java).get()

    @Test
    fun newIntentBeforeCreateIsIgnoredSafely() {
        // singleTask: onNewIntent приходит в живой экземпляр; до инициализации
        // плеера он не должен упасть (Robolectric-тесты без onCreate).
        val activity = activity()
        activity.handleNewIntent(Intent())
    }

    @Test
    fun playerMenuOffersPipOnlyWhenAvailable() {
        val activity = activity()
        assertEquals(
            listOf(
                R.string.menu_switch_source,
                R.string.menu_audio_tracks,
                R.string.menu_timeshift,
                R.string.menu_pip,
                R.string.menu_sleep_timer
            ),
            activity.playerMenuOptions(pipAvailable = true)
        )
        assertEquals(
            listOf(
                R.string.menu_switch_source,
                R.string.menu_audio_tracks,
                R.string.menu_timeshift,
                R.string.menu_sleep_timer
            ),
            activity.playerMenuOptions(pipAvailable = false)
        )
    }

    @Test
    fun volumeKeysAndArrowsAdjustMusicStream() {
        val activity = activity()
        val audio = activity.getSystemService(AudioManager::class.java)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 5, 0)

        activity.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_UP, 0))
        assertEquals(6, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
        activity.onKeyDown(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_DOWN, 0))
        assertEquals(5, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }

    @Test
    fun pipBlocksInvisibleUiKeysOnlyInPip() {
        val activity = activity()

        for (key in listOf(
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_INFO,
            KeyEvent.KEYCODE_CAPTIONS,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN
        )) {
            assertTrue("в PiP должна подавляться $key", activity.pipBlocksKey(key, inPip = true))
            assertFalse("вне PiP клавиша $key не блокируется", activity.pipBlocksKey(key, inPip = false))
        }
    }

    @Test
    fun playbackKeysStayLiveInPip() {
        val activity = activity()

        // Переключение каналов, плей/пауза и цифры работают и в плавающем окне.
        // BACK тоже жив: с пульта это «стоп» — закрывает PiP и останавливает показ.
        for (key in listOf(
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER,
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_5
        )) {
            assertFalse("в PiP не должна подавляться $key", activity.pipBlocksKey(key, inPip = true))
        }
    }

    @Test
    fun goingHomeWithoutPlaybackDoesNotEnterPip() {
        val activity = activity()
        shadowOf(activity.packageManager).setSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE, true)

        // Ни канала, ни onCreate — нажатие HOME не должно ни падать, ни звать в PiP.
        activity.userLeaveHint()

        assertFalse(activity.isInPictureInPictureMode)
    }
}
