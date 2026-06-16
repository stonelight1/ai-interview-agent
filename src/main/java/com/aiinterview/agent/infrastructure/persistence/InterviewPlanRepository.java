package com.aiinterview.agent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface InterviewPlanRepository extends JpaRepository<InterviewPlanEntity, Long> {
    Optional<InterviewPlanEntity> findBySessionId(String sessionId);
}
