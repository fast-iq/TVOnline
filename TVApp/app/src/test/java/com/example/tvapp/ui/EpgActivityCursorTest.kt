package com.example.tvapp.ui

import android.os.Looper
import android.view.KeyEvent
import com.example.tvapp.data.AppPreferences
import com.example.tvapp.data.Channel
import com.example.tvapp.data.ChannelList
import com.example.tvapp.data.EpgDiskCodec
import com.example.tvapp.data.LimeHdClient
import com.example.tvapp.data.Program
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Курсор расписания: чистая логика выбора цели + сквозная проверка, что D-pad
 * клавиши доходят до активности через dispatchKeyEvent (на приставке любой
 * сфокусированный контейнер съедал LEFT/RIGHT раньше onKeyDown).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class EpgActivityCursorTest {

    private val now = System.currentTimeMillis()
    private val minute = 60_000L

    private fun program(channelId: String, title: String, startMin: Long, endMin: Long) = Program(channelId, title, null, now + startMin * minute, now + endMin * minute)

    private val channelA = Channel(
        id = "limehd_a",
        epgId = "epg_a",
        name = "Канал А",
        logoUrl = "",
        streamUrl = "http://127.0.0.1:9/a.m3u8",
        programs = listOf(
            program("limehd_a", "прошло A", -200, -150),
            program("limehd_a", "сейчас A", -10, 50),
            program("limehd_a", "след A-1", 50, 110),
            program("limehd_a", "след A-2", 110, 170)
        )
    )
    private val channelB = Channel(
        id = "limehd_b",
        epgId = "epg_b",
        name = "Канал Б",
        logoUrl = "",
        streamUrl = "http://127.0.0.1:9/b.m3u8",
        programs = listOf(
            program("limehd_b", "сейчас Б", -20, 100),
            program("limehd_b", "след Б", 100, 200)
        )
    )

    private var previousBaseUrl = ""
    private lateinit var context: android.content.Context

    @Before
    fun seed() {
        context = RuntimeEnvironment.getApplication()
        previousBaseUrl = LimeHdClient.baseUrl
        LimeHdClient.baseUrl = "http://127.0.0.1:9/"
        ChannelList.updateChannels(listOf(channelA, channelB))
        seedEpgDiskCache()
    }

    /**
     * Дисковый EPG-кэш с теми же cacheKey, что строит EPGRepository.fetchWideSchedule:
     * фоновая загрузка отдаёт наши передачи вместо generateFallbackEPG-шаблонов.
     */
    private fun seedEpgDiskCache() {
        val prefs = AppPreferences(context)
        val dayKey = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val entries = mutableMapOf<String, List<Program>>()
        for (channel in listOf(channelA, channelB)) {
            for ((from, limit) in listOf(0 to 1, 1 to 1)) {
                val key = "${channel.id}_${prefs.limehdRegion}_${prefs.programTimezoneOffset()}_${from}_${limit}_$dayKey"
                entries[key] = channel.programs
            }
        }
        File(context.filesDir, "epg_cache.json")
            .writeText(EpgDiskCodec.encode(System.currentTimeMillis(), entries))
    }

    @After
    fun cleanUp() {
        LimeHdClient.baseUrl = previousBaseUrl
        File(context.filesDir, "epg_cache.json").delete()
        ChannelList.updateChannels(emptyList())
    }

    // --- чистая логика выбора цели ---

    private val list = listOf(
        program("c", "p1", 0, 60),
        program("c", "p2", 60, 120),
        program("c", "p3", 120, 180)
    )

    @Test
    fun horizontalTargetMovesAlongListAndStopsAtEdges() {
        val p2 = list[1]
        assertSame(list[2], EPGActivity.horizontalTarget(list, p2, back = false))
        assertSame(list[0], EPGActivity.horizontalTarget(list, p2, back = true))
        assertNull(EPGActivity.horizontalTarget(list, list[0], back = true))
        assertNull(EPGActivity.horizontalTarget(list, list[2], back = false))
    }

    @Test
    fun horizontalTargetSnapsToNearestWhenCurrentMissing() {
        val stale = program("c", "proпавшая", 150, 151)
        assertSame(list[2], EPGActivity.horizontalTarget(list, stale, back = false))
        assertNull(EPGActivity.horizontalTarget(emptyList(), stale, back = false))
    }

    @Test
    fun verticalTargetCoversTimeOrFallsBackToLast() {
        assertSame(list[1], EPGActivity.verticalTarget(list, now + 90 * minute))
        assertSame(list[0], EPGActivity.verticalTarget(list, now))
        assertSame(list[2], EPGActivity.verticalTarget(list, now + 179 * minute))
        assertSame(list[2], EPGActivity.verticalTarget(list, now + 9999 * minute))
        assertNull(EPGActivity.verticalTarget(emptyList(), now))
    }

    // --- сквозной тест маршрутизации клавиш через launch ---

    private fun launchActivity(): EPGActivity {
        val activity = Robolectric.buildActivity(EPGActivity::class.java).setup().get()
        repeat(40) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        return activity
    }

    private fun press(activity: EPGActivity, keyCode: Int) {
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun dpadKeysMoveCursorThroughDispatchKeyEvent() {
        val activity = launchActivity()
        assertNotNull("начальный курсор не выбран", activity.cursorProgram)
        assertEquals("сейчас A", activity.cursorProgram?.title)
        assertEquals("limehd_a", activity.cursorChannel?.id)

        press(activity, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("след A-1", activity.cursorProgram?.title)

        press(activity, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("след A-2", activity.cursorProgram?.title)

        press(activity, KeyEvent.KEYCODE_DPAD_RIGHT)
        assertEquals("на краю курсор не уходит", "след A-2", activity.cursorProgram?.title)

        press(activity, KeyEvent.KEYCODE_DPAD_LEFT)
        assertEquals("след A-1", activity.cursorProgram?.title)

        press(activity, KeyEvent.KEYCODE_DPAD_DOWN)
        assertEquals("limehd_b", activity.cursorChannel?.id)
        assertEquals("сейчас Б", activity.cursorProgram?.title)

        press(activity, KeyEvent.KEYCODE_DPAD_UP)
        assertEquals("limehd_a", activity.cursorChannel?.id)
    }
}
