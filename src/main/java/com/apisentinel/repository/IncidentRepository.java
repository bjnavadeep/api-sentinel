package com.apisentinel.repository;

import com.apisentinel.model.Incident;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    Optional<Incident> findFirstByMonitorIdAndResolvedAtIsNull(Long monitorId);
    List<Incident> findTop100ByMonitorIdInOrderByIdDesc(List<Long> monitorIds);
    long countByMonitorIdInAndResolvedAtIsNull(List<Long> monitorIds);
    long countByResolvedAtIsNull();
}
