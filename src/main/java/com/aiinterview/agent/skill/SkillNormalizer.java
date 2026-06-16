package com.aiinterview.agent.skill;

import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
public class SkillNormalizer {

    private static final Map<String, SkillId> ALIASES = Map.ofEntries(
            Map.entry("java", SkillId.JAVA),
            Map.entry("jvm", SkillId.JVM),
            Map.entry("并发", SkillId.CONCURRENCY),
            Map.entry("spring", SkillId.SPRING),
            Map.entry("springboot", SkillId.SPRING_BOOT),
            Map.entry("springcloud", SkillId.SPRING_CLOUD),
            Map.entry("mysql", SkillId.MYSQL),
            Map.entry("mysql索引", SkillId.MYSQL_INDEX),
            Map.entry("索引", SkillId.MYSQL_INDEX),
            Map.entry("事务", SkillId.MYSQL_TRANSACTION),
            Map.entry("redis", SkillId.REDIS),
            Map.entry("aof", SkillId.REDIS_AOF),
            Map.entry("rdb", SkillId.REDIS_RDB),
            Map.entry("缓存击穿", SkillId.REDIS_CACHE_PROBLEMS),
            Map.entry("缓存穿透", SkillId.REDIS_CACHE_PROBLEMS),
            Map.entry("缓存雪崩", SkillId.REDIS_CACHE_PROBLEMS),
            Map.entry("分布式锁", SkillId.REDIS_DISTRIBUTED_LOCK),
            Map.entry("rabbitmq", SkillId.RABBITMQ),
            Map.entry("rocketmq", SkillId.ROCKETMQ),
            Map.entry("kafka", SkillId.KAFKA),
            Map.entry("微服务", SkillId.MICROSERVICE),
            Map.entry("分布式系统", SkillId.DISTRIBUTED_SYSTEM),
            Map.entry("docker", SkillId.DOCKER),
            Map.entry("k8s", SkillId.KUBERNETES),
            Map.entry("kubernetes", SkillId.KUBERNETES),
            Map.entry("项目经验", SkillId.PROJECT_EXPERIENCE),
            Map.entry("系统设计", SkillId.SYSTEM_DESIGN),
            Map.entry("性能优化", SkillId.PERFORMANCE_OPTIMIZATION),
            Map.entry("问题排查", SkillId.TROUBLESHOOTING),
            Map.entry("沟通", SkillId.COMMUNICATION)
    );

    public SkillId normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = raw.toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("-", "")
                .replace("_", "");
        SkillId alias = ALIASES.get(key);
        if (alias != null) {
            return alias;
        }
        try {
            return SkillId.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public Set<SkillId> normalizeAll(Collection<String> rawSkills) {
        Set<SkillId> result = EnumSet.noneOf(SkillId.class);
        if (rawSkills == null) {
            return result;
        }
        rawSkills.stream().map(this::normalize).filter(java.util.Objects::nonNull).forEach(result::add);
        return result;
    }
}
