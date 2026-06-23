package com.aiinterview.agent.infrastructure.persistence;

import jakarta.persistence.*;

@Entity
@Table(name = "interview_plan")
public class InterviewPlanEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true, length = 64)
    private String sessionId;

    @Column(name = "plan_json", nullable = false, columnDefinition = "LONGTEXT")
    private String planJson;

    @Column(name = "plan_summary", columnDefinition = "TEXT")
    private String planSummary;

    protected InterviewPlanEntity() {
    }

    public InterviewPlanEntity(String sessionId, String planJson, String planSummary) {
        this.sessionId = sessionId;
        this.planJson = planJson;
        this.planSummary = planSummary;
    }

    public Long getId() { return id; }
    public String getSessionId() { return sessionId; }
    public String getPlanJson() { return planJson; }
    public String getPlanSummary() { return planSummary; }
}
