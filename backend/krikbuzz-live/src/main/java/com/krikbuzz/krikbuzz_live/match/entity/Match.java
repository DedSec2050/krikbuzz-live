
package com.krikbuzz.krikbuzz_live.match.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "home_team", nullable = false, length = 100)
    private String homeTeam;

    @Column(name = "away_team", nullable = false, length = 100)
    private String awayTeam;

    @Column(nullable = false, length = 150)
    private String venue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status;

    @Column(name = "current_innings", nullable = false)
    private int currentInnings;

    @Column(name = "last_ball_seq", nullable = false)
    private long lastBallSeq;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected Match() {
        // Required by JPA
    }

    public Match(String homeTeam, String awayTeam, String venue) {
        this.homeTeam = homeTeam.trim();
        this.awayTeam = awayTeam.trim();
        this.venue = venue.trim();
        this.status = MatchStatus.SCHEDULED;
        this.currentInnings = 0;
        this.lastBallSeq = 0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getHomeTeam() {
        return homeTeam;
    }

    public String getAwayTeam() {
        return awayTeam;
    }

    public String getVenue() {
        return venue;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public int getCurrentInnings() {
        return currentInnings;
    }

    public long getLastBallSeq() {
        return lastBallSeq;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }
}
