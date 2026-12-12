package com.example.Backend.Directum.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Template Method для регламентных заданий (FR-04, FR-12, FR-08).
 * Базовый класс задаёт неизменный сценарий: замер времени, изоляция ошибок,
 * запись результата в лог. Подклассы реализуют только полезную работу.
 */
public abstract class AbstractScheduledJob {

    private static final Logger log = LoggerFactory.getLogger(AbstractScheduledJob.class);

    protected final void runGuarded() {
        long started = System.currentTimeMillis();
        String name = name();
        try {
            int processed = execute();
            log.info("Scheduled job {} finished: processed={}, durationMs={}",
                    name, processed, System.currentTimeMillis() - started);
        } catch (Exception ex) {
            // Ошибка одного задания не должна останавливать остальные регламенты.
            log.error("Scheduled job {} failed: {}, durationMs={}",
                    name, ex.getClass().getSimpleName(), System.currentTimeMillis() - started);
        }
    }

    protected abstract String name();

    /**
     * @return количество обработанных сущностей для наблюдаемости.
     */
    protected abstract int execute();
}
