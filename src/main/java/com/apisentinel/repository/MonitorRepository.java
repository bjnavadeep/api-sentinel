package com.apisentinel.repository;

import com.apisentinel.model.Monitor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MonitorRepository extends JpaRepository<Monitor, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Monitor m where m.id = :id")
    Optional<Monitor> findForUpdate(@Param("id") Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Monitor m where m.id = :id and m.ownerId = :ownerId")
    Optional<Monitor> findOwnedForUpdate(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("update Monitor m set m.ownerId = :ownerId where m.ownerId is null")
    int claimLegacy(@Param("ownerId") Long ownerId);

    List<Monitor> findAllByOrderByIdAsc();
    List<Monitor> findByOwnerIdOrderByIdAsc(Long ownerId);
    List<Monitor> findByOwnerIdAndActiveTrueOrderByIdAsc(Long ownerId);
    List<Monitor> findByOwnerIdIsNotNullAndActiveTrueOrderByIdAsc();
    boolean existsByIdAndOwnerId(Long id, Long ownerId);
    long countByOwnerId(Long ownerId);
    List<Monitor> findByActiveTrueOrderByIdAsc();
}
