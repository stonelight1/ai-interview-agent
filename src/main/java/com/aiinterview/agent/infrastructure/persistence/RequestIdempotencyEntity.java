package com.aiinterview.agent.infrastructure.persistence;

import com.aiinterview.agent.interview.domain.IdempotencyStatus;
import jakarta.persistence.*;

@Entity
@Table(name = "request_idempotency",
        uniqueConstraints = @UniqueConstraint(name = "uk_idempotency_session_request",
                columnNames = {"session_id", "client_request_id", "request_type"}))
public class RequestIdempotencyEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, length = 64)
    private String sessionId;

    @Column(name = "client_request_id", nullable = false, length = 128)
    private String clientRequestId;

    @Column(name = "request_type", nullable = false, length = 64)
    private String requestType;

    @Column(name = "request_hash", nullable = false, length = 128)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private IdempotencyStatus status;

    @Column(name = "response_json", columnDefinition = "LONGTEXT")
    private String responseJson;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    protected RequestIdempotencyEntity() {
    }

    public RequestIdempotencyEntity(String sessionId, String clientRequestId, String requestType, String requestHash) {
        this.sessionId = sessionId;
        this.clientRequestId = clientRequestId;
        this.requestType = requestType;
        this.requestHash = requestHash;
        this.status = IdempotencyStatus.PROCESSING;
    }

    public Long getId() { return id; }
    public String getSessionId() { return sessionId; }
    public String getClientRequestId() { return clientRequestId; }
    public String getRequestType() { return requestType; }
    public String getRequestHash() { return requestHash; }
    public IdempotencyStatus getStatus() { return status; }
    public String getResponseJson() { return responseJson; }
    public String getErrorCode() { return errorCode; }

    public void markSucceeded(String responseJson) {
        this.status = IdempotencyStatus.SUCCEEDED;
        this.responseJson = responseJson;
        this.errorCode = null;
    }

    public void markFailed(String errorCode) {
        this.status = IdempotencyStatus.FAILED;
        this.errorCode = errorCode;
    }

    public void retry() {
        this.status = IdempotencyStatus.PROCESSING;
        this.errorCode = null;
    }
}
