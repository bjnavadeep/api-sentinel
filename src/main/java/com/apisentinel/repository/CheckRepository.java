package com.apisentinel.repository;

import com.apisentinel.model.CheckResult;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CheckRepository extends JpaRepository<CheckResult, Long> {
    List<CheckResult> findTop40ByMonitorIdOrderByIdDesc(Long monitorId);
    List<CheckResult> findTop15ByMonitorIdInOrderByIdDesc(List<Long> monitorIds);
}
