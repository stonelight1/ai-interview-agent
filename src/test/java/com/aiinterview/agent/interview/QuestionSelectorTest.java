package com.aiinterview.agent.interview;

import com.aiinterview.agent.infrastructure.persistence.QuestionTurnEntity;
import com.aiinterview.agent.interview.domain.DifficultyLevel;
import com.aiinterview.agent.interview.domain.FinalInterviewDecision;
import com.aiinterview.agent.interview.plan.InterviewPlanDocument;
import com.aiinterview.agent.interview.plan.InterviewTopicPlan;
import com.aiinterview.agent.interview.plan.JobProfile;
import com.aiinterview.agent.interview.plan.ResumeProfile;
import com.aiinterview.agent.skill.SkillId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuestionSelectorTest {

    private final QuestionSelector selector = new QuestionSelector();

    @Test
    void selectsUnaskedCoreTopicBeforeFollowUpTargetChanges() {
        InterviewTopicPlan selected = selector.select(plan(),
                List.of(turn(1, "JAVA_CORE"), turn(2, "SPRING_CORE")),
                "SPRING_CORE", FinalInterviewDecision.FOLLOW_UP);

        assertThat(selected.topicId()).isEqualTo("MYSQL_CORE");
    }

    @Test
    void allowsFollowUpAfterCoreTopicsAreCovered() {
        InterviewTopicPlan selected = selector.select(plan(),
                List.of(turn(1, "JAVA_CORE"), turn(2, "SPRING_CORE"),
                        turn(3, "MYSQL_CORE"), turn(4, "REDIS_CORE")),
                "REDIS_CORE", FinalInterviewDecision.FOLLOW_UP);

        assertThat(selected.topicId()).isEqualTo("REDIS_CORE");
    }

    @Test
    void selectsUnaskedNonCoreTopicAfterCoreTopicsAreCovered() {
        InterviewTopicPlan selected = selector.select(plan(),
                List.of(turn(1, "JAVA_CORE"), turn(2, "SPRING_CORE"),
                        turn(3, "MYSQL_CORE"), turn(4, "REDIS_CORE")),
                "REDIS_CORE", FinalInterviewDecision.NEXT_TOPIC);

        assertThat(selected.topicId()).isEqualTo("PROJECT_DESIGN");
    }

    @Test
    void planRejectsInvalidTopicContract() {
        List<InterviewTopicPlan> topics = List.of(
                topic("JAVA_CORE", true, 25, 1, SkillId.JAVA),
                topic("SPRING_CORE", true, 25, 2, SkillId.SPRING_BOOT),
                topic("MYSQL_CORE", true, 25, 3, SkillId.MYSQL),
                topic("", true, 25, 4, SkillId.REDIS));

        assertThatThrownBy(() -> new InterviewPlanDocument(resume(), job(),
                Set.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                topics, "invalid"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("plan contract");
    }

    private QuestionTurnEntity turn(int turnNo, String topicId) {
        InterviewTopicPlan topic = plan().topics().stream()
                .filter(item -> item.topicId().equals(topicId))
                .findFirst()
                .orElseThrow();
        return new QuestionTurnEntity("s1", turnNo, topic.topicId(), topic.name(), "[]", "question");
    }

    private InterviewPlanDocument plan() {
        List<InterviewTopicPlan> topics = List.of(
                topic("JAVA_CORE", true, 20, 1, SkillId.JAVA),
                topic("SPRING_CORE", true, 20, 2, SkillId.SPRING_BOOT),
                topic("MYSQL_CORE", true, 20, 3, SkillId.MYSQL),
                topic("REDIS_CORE", true, 20, 4, SkillId.REDIS),
                topic("PROJECT_DESIGN", false, 20, 5, SkillId.SYSTEM_DESIGN));
        return new InterviewPlanDocument(resume(), job(),
                Set.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                topics, "plan");
    }

    private InterviewTopicPlan topic(String id, boolean core, int weight, int order, SkillId skill) {
        return new InterviewTopicPlan(id, id, core, weight, DifficultyLevel.MEDIUM, List.of(skill), order);
    }

    private ResumeProfile resume() {
        return new ResumeProfile(8, "Java后端开发", List.of(SkillId.JAVA), List.of());
    }

    private JobProfile job() {
        return new JobProfile("Java高级开发工程师",
                List.of(SkillId.JAVA, SkillId.SPRING_BOOT, SkillId.MYSQL, SkillId.REDIS),
                List.of(), List.of());
    }
}
