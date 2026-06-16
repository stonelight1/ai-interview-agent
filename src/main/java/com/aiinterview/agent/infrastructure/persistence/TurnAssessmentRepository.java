package com.aiinterview.agent.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TurnAssessmentRepository extends JpaRepository<TurnAssessmentEntity, Long> {
    Optional<TurnAssessmentEntity> findByQuestionTurnId(Long questionTurnId);
    List<TurnAssessmentEntity> findByQuestionTurnIdIn(Collection<Long> questionTurnIds);
}
