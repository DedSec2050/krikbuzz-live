
package com.krikbuzz.krikbuzz_live.match.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
    name = "balls",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_ball_match_sequence",
            columnNames = {"match_id", "sequence_number"}
        )
    },
    indexes = {
        @Index(
            name = "idx_balls_innings_over",
            columnList = "innings_id, over_number, sequence_number"
        )
    }
)
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "innings_id", nullable = false)
    private Innings innings;

    @Column(name = "sequence_number", nullable = false)
    private long sequenceNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(nullable = false, length = 100)
    private String striker;

    @Column(name = "non_striker", nullable = false, length = 100)
    private String nonStriker;

    @Column(nullable = false, length = 100)
    private String bowler;

    @Column(name = "runs_off_bat", nullable = false)
    private int runsOffBat;

    @Column(name = "extras", nullable = false)
    private int extras;

    @Column(name = "total_runs", nullable = false)
    private int totalRuns;

    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_type", nullable = false, length = 20)
    private DeliveryType deliveryType;

    @Column(name = "is_legal_delivery", nullable = false)
    private boolean legalDelivery;

    @Enumerated(EnumType.STRING)
    @Column(name = "wicket_type", length = 30)
    private WicketType wicketType;

    @Column(name = "dismissed_batter", length = 100)
    private String dismissedBatter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Ball() {
        // Required by JPA
    }

    public Ball(
            Match match,
            Innings innings,
            long sequenceNumber,
            int overNumber,
            String striker,
            String nonStriker,
            String bowler,
            int runsOffBat,
            int extras,
            DeliveryType deliveryType,
            WicketType wicketType
    ) {
        this(
                match,
                innings,
                sequenceNumber,
                overNumber,
                striker,
                nonStriker,
                bowler,
                runsOffBat,
                extras,
                deliveryType,
                wicketType,
                wicketType == null ? null : striker
        );
    }

    public Ball(
            Match match,
            Innings innings,
            long sequenceNumber,
            int overNumber,
            String striker,
            String nonStriker,
            String bowler,
            int runsOffBat,
            int extras,
            DeliveryType deliveryType,
            WicketType wicketType,
            String dismissedBatter
    ) {
        this.match = Objects.requireNonNull(match);
        this.innings = Objects.requireNonNull(innings);

        if (sequenceNumber <= 0) {
            throw new IllegalArgumentException(
                "Sequence number must be positive"
            );
        }

        if (overNumber <= 0) {
            throw new IllegalArgumentException(
                "Over number must be positive"
            );
        }

        if (runsOffBat < 0 || extras < 0) {
            throw new IllegalArgumentException(
                "Runs and extras cannot be negative"
            );
        }

        this.sequenceNumber = sequenceNumber;
        this.overNumber = overNumber;
        this.striker = requireName(striker, "Striker");
        this.nonStriker = requireName(nonStriker, "Non-striker");
        this.bowler = requireName(bowler, "Bowler");

        this.runsOffBat = runsOffBat;
        this.extras = extras;
        this.totalRuns = runsOffBat + extras;

        this.deliveryType = Objects.requireNonNull(deliveryType);
        this.legalDelivery = deliveryType.isLegalDelivery();
        this.wicketType = wicketType;

        if (wicketType == null && dismissedBatter != null) {
            throw new IllegalArgumentException(
                    "A dismissed batter requires a wicket"
            );
        }

        if (wicketType != null) {
            String dismissedName = requireName(
                    dismissedBatter,
                    "Dismissed batter"
            );

            if (!dismissedName.equals(this.striker)
                    && !dismissedName.equals(this.nonStriker)) {
                throw new IllegalArgumentException(
                        "Dismissed batter must be the striker or non-striker"
                );
            }

            this.dismissedBatter = dismissedName;
        }
    }

    private static String requireName(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                field + " cannot be blank"
            );
        }

        String trimmed = value.trim();

        if (trimmed.length() > 100) {
            throw new IllegalArgumentException(
                field + " cannot exceed 100 characters"
            );
        }

        return trimmed;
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

    public Innings getInnings() {
        return innings;
    }

    public long getSequenceNumber() {
        return sequenceNumber;
    }

    public int getOverNumber() {
        return overNumber;
    }

    public String getStriker() {
        return striker;
    }

    public String getNonStriker() {
        return nonStriker;
    }

    public String getBowler() {
        return bowler;
    }

    public int getRunsOffBat() {
        return runsOffBat;
    }

    public int getExtras() {
        return extras;
    }

    public int getTotalRuns() {
        return totalRuns;
    }

    public DeliveryType getDeliveryType() {
        return deliveryType;
    }

    public boolean isLegalDelivery() {
        return legalDelivery;
    }

    public WicketType getWicketType() {
        return wicketType;
    }

    public String getDismissedBatter() {
        return dismissedBatter;
    }

    public boolean isWicket() {
        return wicketType != null;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
