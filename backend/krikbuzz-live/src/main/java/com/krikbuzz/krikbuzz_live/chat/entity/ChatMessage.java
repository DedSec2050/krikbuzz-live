
package com.krikbuzz.krikbuzz_live.chat.entity;

import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.match.entity.Match;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "chat_messages",
    indexes = {
        @Index(
            name = "idx_chat_messages_match_created",
            columnList = "match_id, created_at"
        ),
        @Index(
            name = "idx_chat_messages_user",
            columnList = "user_id"
        )
    }
)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "message_text", nullable = false, length = 2000)
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ChatMessage() {
    }

    public ChatMessage(Match match, User user, String text) {

        if (match == null) {
            throw new IllegalArgumentException("Match is required");
        }

        if (user == null) {
            throw new IllegalArgumentException("User is required");
        }

        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Message cannot be blank");
        }

        String normalizedText = text.trim();

        if (normalizedText.length() > 2000) {
            throw new IllegalArgumentException(
                    "Message cannot exceed 2000 characters"
            );
        }

        this.match = match;
        this.user = user;
        this.text = normalizedText;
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

    public User getUser() {
        return user;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
