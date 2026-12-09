package com.example.tvapp.player

import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Залипание живого эфира: позиция стоит >= 30 с при playing — RECOVER (свежий URL);
 * повторное залипание без оздоровления — REINIT (пересборка плеера); всё остальное — NONE.
 */
class StallWatchdogTest {

    private var now = 1_000_000L
    private lateinit var watchdog: StallWatchdog

    @Before
    fun setUp() {
        now = 1_000_000L
        watchdog = StallWatchdog(stallTimeoutMs = 30_000L, cooldownMs = 60_000L, healthyMs = 300_000L, clock = { now })
    }

    private fun tick(isPlaying: Boolean = true, positionMs: Long) = watchdog.onTick(isPlaying, positionMs)

    /** После RECOVER эфир должен «поиграть здоровым» дольше healthyMs. */
    private fun healthyPlayback(minutesMs: Long = 360_000L, from: Long = 100L) {
        var position = from
        var played = 0L
        while (played < minutesMs) {
            now += 5_000
            position += 5_000
            played += 5_000
            assertEquals(StallAction.NONE, tick(positionMs = position))
        }
    }

    @Test
    fun advancingPositionNeverRecovers() {
        var position = 0L
        repeat(20) {
            assertEquals(StallAction.NONE, tick(positionMs = position))
            position += 5_000
            now += 5_000
        }
    }

    @Test
    fun frozenPositionTriggersRecoverAfterTimeout() {
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
        now += 10_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
        now += 20_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
    }

    @Test
    fun repeatedStallIsSuppressedByCooldownButEscalates() {
        tick(positionMs = 100L)
        now += 31_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
        // Позиция по-прежнему стоит, но кулдаун не даёт перезапускать каждые 5 секунд.
        now += 10_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
        now += 30_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L)) // кулдаун ещё действует
        now += 40_000
        // Кулдаун истёк, оздоровления не было — эскалация: полная пересборка плеера.
        assertEquals(StallAction.REINIT, tick(positionMs = 100L))
    }

    @Test
    fun ladderResetsAfterHealthyPlayback() {
        tick(positionMs = 100L)
        now += 31_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
        healthyPlayback(from = 200L)
        // Давно здоровая игра — снова начинаем с лёгкого лечения.
        now += 31_000
        assertEquals(StallAction.NONE, tick(positionMs = 9_000L)) // позиция сдвинулась — отсчёт заново
        now += 31_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 9_000L))
    }

    @Test
    fun reinitResetsLadderViaForgetRecoveries() {
        tick(positionMs = 100L)
        now += 31_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
        now += 61_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L)) // первый тик после сброса — посев позиции
        now += 61_000
        assertEquals(StallAction.REINIT, tick(positionMs = 100L))
        watchdog.forgetRecoveries()
        // После пересборки снова первая ступень.
        now += 61_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L)) // посев
        now += 61_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
    }

    @Test
    fun resumedProgressCancelsPendingStall() {
        tick(positionMs = 100L)
        now += 25_000
        assertEquals(StallAction.NONE, tick(positionMs = 150L))
        now += 25_000
        assertEquals(StallAction.NONE, tick(positionMs = 150L))
        now += 10_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 150L))
    }

    @Test
    fun pausedPlayerIsNotStall() {
        tick(positionMs = 100L)
        now += 120_000
        assertEquals(StallAction.NONE, tick(isPlaying = false, positionMs = 100L))
        // После снятия с паузы отсчёт начинается заново.
        now += 29_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
        now += 1_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
        now += 30_000
        assertEquals(StallAction.RECOVER, tick(positionMs = 100L))
    }

    @Test
    fun resetForgetsHistory() {
        tick(positionMs = 100L)
        now += 25_000
        watchdog.reset()
        now += 25_000
        assertEquals(StallAction.NONE, tick(positionMs = 100L))
    }
}
