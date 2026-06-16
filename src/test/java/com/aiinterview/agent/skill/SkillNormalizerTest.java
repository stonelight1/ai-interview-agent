package com.aiinterview.agent.skill;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SkillNormalizerTest {

    private final SkillNormalizer normalizer = new SkillNormalizer();

    @Test
    void normalizesCommonAliases() {
        assertThat(normalizer.normalize("Spring Boot")).isEqualTo(SkillId.SPRING_BOOT);
        assertThat(normalizer.normalize("K8S")).isEqualTo(SkillId.KUBERNETES);
        assertThat(normalizer.normalize("AOF")).isEqualTo(SkillId.REDIS_AOF);
    }
}
