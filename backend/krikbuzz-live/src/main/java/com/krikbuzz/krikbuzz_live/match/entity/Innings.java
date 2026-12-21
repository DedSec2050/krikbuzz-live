
package com.krikbuzz.krikbuzz_live.match.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "match_innings",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_match_innings_number",
            columnNames = {"match_id", "innings_number"}
        )
    }
)
public class Innings {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "batting_team", nullable = false, length = 100)
    private String battingTeam;

    @Column(name = "bowling_team", nullable = false, length = 100)
    private String bowlingTeam;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InningsStatus status;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Column(nullable = false)
    private short wickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected Innings() {
        // Required by JPA
    }

    public Innings(
            Match match,
            int inningsNumber,
            String battingTeam,
            String bowlingTeam
    ) {
        this.match = match;
        this.inningsNumber = inningsNumber;
        this.battingTeam = battingTeam.trim();
        this.bowlingTeam = bowlingTeam.trim();
        this.status = InningsStatus.NOT_STARTED;
        this.totalRuns = 0;
        this.wickets = 0;
        this.legalBalls = 0;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public int getInningsNumber() {
        return inningsNumber;
    }

    public String getBattingTeam() {
        return battingTeam;
    }

    public String getBowlingTeam() {
        return bowlingTeam;
    }

    public InningsStatus getStatus() {
        return status;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public short getWickets() {
        return wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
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

    public void recordDelivery(Ball ball) {

        if (wickets >= 10) {
            throw new IllegalStateException(
                    "Cannot record a delivery after the innings is all out"
            );
        }
        if (status == InningsStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Cannot record a delivery in a completed innings"
            );
        }

        if (!match.getId().equals(ball.getMatch().getId()) ||
                !id.equals(ball.getInnings().getId())) {
            throw new IllegalArgumentException(
                    "Ball does not belong to this innings"
            );
        }

        if (status == InningsStatus.NOT_STARTED) {
            status = InningsStatus.IN_PROGRESS;
            startedAt = Instant.now();
        }

        totalRuns += ball.getTotalRuns();

        if (ball.isWicket()) {
            wickets++;
        }

        if (ball.isLegalDelivery()) {
            legalBalls++;
        }
    }

    public void complete() {
        if (status == InningsStatus.COMPLETED) {
            return;
        }

        status = InningsStatus.COMPLETED;
        completedAt = Instant.now();
    }
}
