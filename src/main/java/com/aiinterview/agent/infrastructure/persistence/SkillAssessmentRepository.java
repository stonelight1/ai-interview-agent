package com.aiinterview.agent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SkillAssessmentRepository extends JpaRepository<SkillAssessmentEntity, Long> {
    List<SkillAssessmentEntity> findBySessionId(String sessionId);
    void deleteBySessionId(String sessionId);
}
