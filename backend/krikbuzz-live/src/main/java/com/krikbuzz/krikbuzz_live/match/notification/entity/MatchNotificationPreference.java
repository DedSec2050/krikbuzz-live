
package com.krikbuzz.krikbuzz_live.match.notification.entity;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.match.entity.Match;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "match_notification_preferences",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_match_notification_preference_user_match",
            columnNames = {"user_id", "match_id"}
        )
    }
)
public class MatchNotificationPreference {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "wickets_enabled", nullable = false)
    private boolean wicketsEnabled = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MatchNotificationPreference() {
    }

    public MatchNotificationPreference(User user, Match match) {
        this.user = user;
        this.match = match;
        this.wicketsEnabled = true;
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public void setWicketsEnabled(boolean enabled) {
        this.wicketsEnabled = enabled;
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

    public boolean isWicketsEnabled() {
        return wicketsEnabled;
    }
}
