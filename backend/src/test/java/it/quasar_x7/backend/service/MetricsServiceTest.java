package it.quasar_x7.backend.service;

import it.quasar_x7.backend.entity.Metrics;
import it.quasar_x7.backend.repository.MetricsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MetricsServiceTest {

    @Mock
    private MetricsRepository repository;

    @Test
    void deleteExpiredBatchReturnsZeroWhenNothingExpired() {
        when(repository.findByTimestampLessThanOrderByIdAsc("2026-12-04 16:00:00", PageRequest.of(0, 200)))
                .thenReturn(List.of());

        MetricsService service = new MetricsService(repository);
        int deleted = service.deleteExpiredBatch("2026-12-04 16:00:00", 200);

        assertEquals(0, deleted);
        verify(repository, never()).deleteAll(any());
    }

    @Test
    void deleteExpiredBatchDeletesAndFlushesExpiredRows() {
        Metrics oldMetric = new Metrics();
        oldMetric.setId(1L);
        List<Metrics> batch = List.of(oldMetric);

        when(repository.findByTimestampLessThanOrderByIdAsc("2026-12-04 16:00:00", PageRequest.of(0, 200)))
                .thenReturn(batch);

        MetricsService service = new MetricsService(repository);
        int deleted = service.deleteExpiredBatch("2026-12-04 16:00:00", 200);

        assertEquals(1, deleted);
        verify(repository).deleteAll(batch);
        verify(repository).flush();
    }
}
