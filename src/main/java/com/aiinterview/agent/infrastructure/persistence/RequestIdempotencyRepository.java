package com.aiinterview.agent.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RequestIdempotencyRepository extends JpaRepository<RequestIdempotencyEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select r from RequestIdempotencyEntity r
            where r.sessionId = :sessionId
              and r.clientRequestId = :clientRequestId
              and r.requestType = :requestType
            """)
    Optional<RequestIdempotencyEntity> findForUpdate(
            @Param("sessionId") String sessionId,
            @Param("clientRequestId") String clientRequestId,
            @Param("requestType") String requestType);
}
