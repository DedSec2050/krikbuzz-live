package com.krikbuzz.krikbuzz_live.prediction.entity;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.match.entity.Innings;
import com.krikbuzz.krikbuzz_live.match.entity.Match;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "predictions",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_prediction_user_over",
                        columnNames = {
                                "user_id",
                                "match_id",
                                "innings_id",
                                "over_number"
                        }
                )
        },
        indexes = {
                @Index(
                        name = "idx_predictions_match_leaderboard",
                        columnList = "match_id, points"
                ),
                @Index(
                        name = "idx_predictions_innings_over",
                        columnList = "innings_id, over_number"
                )
        }
)
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false)
    private Innings innings;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PredictionBucket bucket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PredictionStatus status;

    @Column(nullable = false)
    private int points;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant scoredAt;

    protected Prediction() {
    }

    public Prediction(
            User user,
            Match match,
            Innings innings,
            int overNumber,
            PredictionBucket bucket
    ) {

        if (!innings.getMatch().getId().equals(match.getId())) {
            throw new IllegalArgumentException(
                    "Innings does not belong to match"
            );
        }
        if (overNumber < 1) {
            throw new IllegalArgumentException(
                    "Over number must be at least 1"
            );
        }

        this.user = user;
        this.match = match;
        this.innings = innings;
        this.overNumber = overNumber;
        this.bucket = bucket;
        this.status = PredictionStatus.PENDING;
        this.points = 0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public void score(int points) {
        if (status == PredictionStatus.SCORED) {
            throw new IllegalStateException(
                    "Prediction has already been scored"
            );
        }

        if (points < 0) {
            throw new IllegalArgumentException(
                    "Points cannot be negative"
            );
        }

        this.points = points;
        this.status = PredictionStatus.SCORED;
        this.scoredAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Match getMatch() {
        return match;
    }

    public Innings getInnings() {
        return innings;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public PredictionBucket getBucket() {
        return bucket;
    }

    public PredictionStatus getStatus() {
        return status;
    }

    public int getPoints() {
        return points;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getScoredAt() {
        return scoredAt;
    }
}