package it.quasar_x7.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MetricsRetentionSchedulerTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-09T16:00:00Z"), ZoneOffset.UTC);

    @Mock
    private MetricsService metricsService;

    @Test
    void purgeExpiredMetricsDeletesBatchesUntilEmpty() {
        when(metricsService.deleteExpiredBatch("2026-12-04 16:00:00", 200))
                .thenReturn(200)
                .thenReturn(45);

        MetricsRetentionScheduler scheduler = new MetricsRetentionScheduler(metricsService, 5, FIXED_CLOCK);
        scheduler.purgeExpiredMetrics();

        verify(metricsService, times(2)).deleteExpiredBatch("2026-12-04 16:00:00", 200);
    }

    @Test
    void purgeExpiredMetricsSkipsWhenRetentionDisabled() {
        MetricsRetentionScheduler scheduler = new MetricsRetentionScheduler(metricsService, 0, FIXED_CLOCK);
        scheduler.purgeExpiredMetrics();

        verify(metricsService, never()).deleteExpiredBatch(anyString(), anyInt());
    }
}
