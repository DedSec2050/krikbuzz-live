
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

    public long nextBallSequence() {
        if (status != MatchStatus.LIVE) {
            throw new IllegalStateException(
                    "Cannot record a delivery when the match is not live"
            );
        }

        return ++lastBallSeq;
    }

    public void startInnings(int inningsNumber) {
        if (inningsNumber < 1 || inningsNumber > 2) {
            throw new IllegalArgumentException(
                    "Innings number must be 1 or 2"
            );
        }
        if (inningsNumber > currentInnings + 1) {
            throw new IllegalStateException(
                    "Cannot skip an innings"
            );
        }

        if (status == MatchStatus.COMPLETED ||
                status == MatchStatus.ABANDONED) {
            throw new IllegalStateException(
                    "Cannot start an innings for a finished match"
            );
        }

        if (status == MatchStatus.SCHEDULED) {
            status = MatchStatus.LIVE;
            startedAt = Instant.now();
        }

        if (inningsNumber < currentInnings) {
            throw new IllegalStateException(
                    "Cannot move the match to an earlier innings"
            );
        }

        currentInnings = inningsNumber;
    }

    public void complete() {
        if (status != MatchStatus.LIVE) {
            throw new IllegalStateException(
                    "Only a live match can be completed"
            );
        }

        status = MatchStatus.COMPLETED;
        completedAt = Instant.now();
    }

    public void abandon() {
        if (status == MatchStatus.LIVE) {
            status = MatchStatus.ABANDONED;
            completedAt = Instant.now();
        }
    }
}
