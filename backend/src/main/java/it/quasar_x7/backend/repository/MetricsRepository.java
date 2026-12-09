package it.quasar_x7.backend.repository;

import it.quasar_x7.backend.entity.Metrics; // Importa l'entità Metrics
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface MetricsRepository extends JpaRepository<Metrics, Long> {
    /**
     * Restituisce le ultime 10 metriche ordinate dalla più recente alla più vecchia
     * 
     * Genera la query:
     * SELECT * FROM metrics ORDER BY id DESC LIMIT 10;
     * 
     * @return Lista di metriche
     */
    List<Metrics> findTop10ByOrderByIdDesc();

    /**
     * Restituisce un batch di metriche precedenti al cutoff (formato YYYY-MM-DD HH:MM:SS).
     */
    List<Metrics> findByTimestampLessThanOrderByIdAsc(String cutoff, Pageable pageable);
}