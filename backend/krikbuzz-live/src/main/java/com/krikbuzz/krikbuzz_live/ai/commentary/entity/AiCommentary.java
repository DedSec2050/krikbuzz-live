package com.krikbuzz.krikbuzz_live.ai.commentary.entity;

import com.krikbuzz.krikbuzz_live.match.entity.Ball;
import com.krikbuzz.krikbuzz_live.match.entity.Match;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "ai_commentary",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uq_ai_commentary_ball",
                        columnNames = "ball_id"
                )
        },
        indexes = {
                @Index(
                        name = "idx_ai_commentary_match_created",
                        columnList = "match_id, created_at"
                )
        }
)
public class AiCommentary {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ball_id", nullable = false, unique = true)
    private Ball ball;

    @Column(name = "commentary_text", nullable = false, length = 2000)
    private String text;

    @Column(name = "provider", nullable = false, length = 100)
    private String provider;

    @Column(name = "deployment", nullable = false, length = 200)
    private String deployment;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AiCommentary() {
    }

    public AiCommentary(
            Match match,
            Ball ball,
            String text,
            String provider,
            String deployment
    ) {
        if (match == null || ball == null) {
            throw new IllegalArgumentException(
                    "Match and ball are required"
            );
        }

        if (text == null || text.isBlank() || text.length() > 2000) {
            throw new IllegalArgumentException(
                    "Commentary must contain between 1 and 2000 characters"
            );
        }

        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("Provider is required");
        }

        if (deployment == null || deployment.isBlank()) {
            throw new IllegalArgumentException("Deployment is required");
        }

        if (!match.getId().equals(ball.getMatch().getId())) {
            throw new IllegalArgumentException(
                    "Ball does not belong to the supplied match"
            );
        }

        this.match = match;
        this.ball = ball;
        this.text = text.trim();
        this.provider = provider;
        this.deployment = deployment;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public Ball getBall() {
        return ball;
    }

    public String getText() {
        return text;
    }

    public String getProvider() {
        return provider;
    }

    public String getDeployment() {
        return deployment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}