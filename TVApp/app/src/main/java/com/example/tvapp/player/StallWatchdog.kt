package com.example.tvapp.player

/**
 * Действие по итогам проверки залипания воспроизведения:
 * RECOVER — свежий URL тем же плеером; REINIT — полная пересборка плеера.
 */
internal enum class StallAction { NONE, RECOVER, REINIT }

/**
 * Детектор «заморозки» живого эфира: плеер в состоянии playing, но позиция не
 * движется дольше [stallTimeoutMs] — поток завис без ошибки, ExoPlayer сам не оклемается.
 * Первая заморозка — [StallAction.RECOVER] (свежий URL). Если сразу после неё эфир
 * залип снова (оздоровления дольше [healthyMs] не было) — [StallAction.REINIT]:
 * рефетч URL помогает не всегда, а пересоздание плеера помогает стабильно
 * (тот же путь, что ручная смена канала).
 * Чистая логика с инъекцией времени — покрыта тестами; периодический вызов — из TVPlayerManager.
 */
internal class StallWatchdog(
    private val stallTimeoutMs: Long = 30_000L,
    private val cooldownMs: Long = 60_000L,
    private val healthyMs: Long = 5 * 60_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private var lastPosition = -1L
    private var progressAt = 0L
    private var recoveryCooldownUntil = 0L
    private var escalatedNext = false
    private var lastRecoveryAt = 0L

    /** Сбрасывает состояние (при смене канала/перезапуске). */
    fun reset() {
        lastPosition = -1L
        progressAt = 0L
    }

    /** Забыть историю восстановлений (после успешного REINIT). */
    fun forgetRecoveries() {
        reset()
        escalatedNext = false
        lastRecoveryAt = 0L
    }

    /**
     * @param isPlaying плеер реально играет (пауза/буфер — не залипание, их лечит другая логика)
     * @param positionMs текущая позиция воспроизведения
     */
    fun onTick(isPlaying: Boolean, positionMs: Long): StallAction {
        val now = clock()
        if (!isPlaying) {
            reset()
            return StallAction.NONE
        }
        if (positionMs != lastPosition) {
            lastPosition = positionMs
            progressAt = now
            // Долгая здоровая игра закрывает главу предыдущих восстановлений.
            if (lastRecoveryAt != 0L && now - lastRecoveryAt > healthyMs) {
                escalatedNext = false
                lastRecoveryAt = 0L
            }
            return StallAction.NONE
        }
        if (progressAt == 0L) {
            progressAt = now
            return StallAction.NONE
        }
        if (now < recoveryCooldownUntil) return StallAction.NONE
        if (now - progressAt < stallTimeoutMs) return StallAction.NONE
        recoveryCooldownUntil = now + cooldownMs
        lastRecoveryAt = now
        reset()
        if (escalatedNext) {
            escalatedNext = false
            return StallAction.REINIT
        }
        escalatedNext = true
        return StallAction.RECOVER
    }
}
