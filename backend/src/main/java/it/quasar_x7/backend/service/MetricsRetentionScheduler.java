package it.quasar_x7.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Job periodico che elimina in batch le metriche più vecchie della soglia di retention configurata.
 */
@Component
public class MetricsRetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(MetricsRetentionScheduler.class);
    private static final DateTimeFormatter TIMESTAMP_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int BATCH_SIZE = 200;

    private final MetricsService metricsService;
    private final int retentionDays;
    private final Clock clock;

    @Autowired
    public MetricsRetentionScheduler(
            MetricsService metricsService,
            @Value("${app.metrics.retention-days:5}") int retentionDays) {
        this(metricsService, retentionDays, Clock.systemDefaultZone());
    }

    MetricsRetentionScheduler(MetricsService metricsService, int retentionDays, Clock clock) {
        this.metricsService = metricsService;
        this.retentionDays = retentionDays;
        this.clock = clock;
    }

    /**
     * Esegue la pulizia 60 s dopo l'avvio e poi ogni ora, processando piccoli batch
     * per evitare transazioni lunghe e lock prolungati su PostgreSQL.
     */
    @Scheduled(fixedDelayString = "${app.metrics.cleanup-interval-ms:3600000}", initialDelayString = "${app.metrics.cleanup-initial-delay-ms:60000}")
    public void purgeExpiredMetrics() {
        if (retentionDays <= 0) {
            return;
        }

        String cutoff = LocalDateTime.now(clock)
                .minusDays(retentionDays)
                .format(TIMESTAMP_FORMATTER);

        int totalDeleted = 0;
        int deleted;
        do {
            deleted = metricsService.deleteExpiredBatch(cutoff, BATCH_SIZE);
            totalDeleted += deleted;
        } while (deleted == BATCH_SIZE);

        if (totalDeleted > 0) {
            log.info("Retention metriche ({} giorni): eliminati {} record precedenti a {}",
                    retentionDays, totalDeleted, cutoff);
        }
    }
}
