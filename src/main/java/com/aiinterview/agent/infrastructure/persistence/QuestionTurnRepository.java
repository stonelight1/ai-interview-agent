package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.interview.domain.QuestionTurnStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface QuestionTurnRepository extends JpaRepository<QuestionTurnEntity, Long> {
    Optional<QuestionTurnEntity> findFirstBySessionIdAndStatusOrderByTurnNoAsc(
            String sessionId, QuestionTurnStatus status);
    Optional<QuestionTurnEntity> findBySessionIdAndTurnNo(String sessionId, int turnNo);
    List<QuestionTurnEntity> findBySessionIdOrderByTurnNoAsc(String sessionId);
}
