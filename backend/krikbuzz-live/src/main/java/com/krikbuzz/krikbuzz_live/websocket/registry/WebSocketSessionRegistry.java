
package com.krikbuzz.krikbuzz_live.websocket.registry;

import tools.jackson.databind.ObjectMapper;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryResponse;
import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionRegistry {

    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int SEND_BUFFER_SIZE_LIMIT = 512 * 1024;
    private static final int MAX_PENDING_EVENTS = 1_000;

    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<UUID,
            ConcurrentHashMap<String, ClientConnection>> connections =
            new ConcurrentHashMap<>();

    public WebSocketSessionRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public void register(
            WebSocketSession session,
            UUID matchId,
            long since,
            long commentarySince
    ) {
        WebSocketSession decoratedSession =
                new ConcurrentWebSocketSessionDecorator(
                        session,
                        SEND_TIME_LIMIT_MS,
                        SEND_BUFFER_SIZE_LIMIT
                );

        ClientConnection connection = new ClientConnection(
                decoratedSession,
                matchId,
                since,
                commentarySince
        );

        connections.computeIfAbsent(
                matchId,
                ignored -> new ConcurrentHashMap<>()
        ).put(session.getId(), connection);
    }

    public void completeReplay(
            String sessionId,
            UUID matchId,
            List<BallResponse> historicalBalls
    ) throws IOException {

        ClientConnection connection = find(sessionId, matchId);

        if (connection == null) {
            return;
        }

        synchronized (connection) {

            if (!connection.replaying) {
                return;
            }

            // Historical balls must be delivered in sequence order.
            for (BallResponse ball : historicalBalls) {

                if (ball.seq() <= connection.lastSentSeq) {
                    continue;
                }

                // The database replay should contain every sequence
                // after the supplied cursor.
                long expectedSequence = connection.lastSentSeq + 1;

                if (ball.seq() != expectedSequence) {
                    throw new IllegalStateException(
                            "Missing ball sequence during replay. Expected "
                                    + expectedSequence
                                    + " but received "
                                    + ball.seq()
                    );
                }

                sendBall(connection, ball);
                connection.lastSentSeq = ball.seq();
            }

            connection.pendingBalls.headMap(
                    connection.lastSentSeq,
                    true
            ).clear();
            
            connection.replaying = false;


            // Deliver live events buffered while history was loading.
            drainContiguousBalls(connection);
        }
    }

    public void broadcast(BallResponse ball) {

        var matchConnections = connections.get(ball.matchId());

        if (matchConnections == null || matchConnections.isEmpty()) {
            return;
        }

        for (var entry : matchConnections.entrySet()) {

            ClientConnection connection = entry.getValue();

            synchronized (connection) {

                if (!connection.session.isOpen()) {
                    remove(connection.session, connection.matchId);
                    continue;
                }

                // Ignore stale or duplicate ball events.
                if (ball.seq() <= connection.lastSentSeq) {
                    continue;
                }

                connection.pendingBalls.put(ball.seq(), ball);

                if (connection.pendingBalls.size() > MAX_PENDING_EVENTS) {
                    close(connection);
                    continue;
                }

                if (connection.replaying) {
                    continue;
                }

                try {
                    drainContiguousBalls(connection);
                } catch (IOException exception) {
                    close(connection);
                }
            }
        }

        removeEmptyMatch(matchConnections, ball.matchId());
    }

    private void drainContiguousBalls(
            ClientConnection connection
    ) throws IOException {

        while (true) {

            long expectedSequence = connection.lastSentSeq + 1;

            BallResponse next =
                    connection.pendingBalls.get(expectedSequence);

            if (next == null) {
                return;
            }

            sendBall(connection, next);

            connection.pendingBalls.remove(expectedSequence);
            connection.lastSentSeq = expectedSequence;
        }
    }

    private void sendBall(
            ClientConnection connection,
            BallResponse ball
    ) throws IOException {

        String payload = objectMapper.writeValueAsString(ball);

        connection.session.sendMessage(
                new TextMessage(payload)
        );
    }

    public void broadcastChat(
            UUID matchId,
            ChatWebSocketMessage message
    ) {

        var matchConnections = connections.get(matchId);

        if (matchConnections == null || matchConnections.isEmpty()) {
            return;
        }

        String payload;

        try {
            payload = objectMapper.writeValueAsString(message);
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Failed to serialize chat message",
                    exception
            );
        }

        TextMessage textMessage = new TextMessage(payload);

        for (var entry : matchConnections.entrySet()) {

            ClientConnection connection = entry.getValue();

            synchronized (connection) {

                if (!connection.session.isOpen()) {
                    remove(connection.session, matchId);
                    continue;
                }

                try {
                    connection.session.sendMessage(textMessage);
                } catch (IOException exception) {
                    close(connection);
                }
            }
        }

        removeEmptyMatch(matchConnections, matchId);
    }

    public void broadcastCommentary(
            UUID matchId,
            AiCommentaryWebSocketMessage message
    ) {

        var matchConnections = connections.get(matchId);

        if (matchConnections == null || matchConnections.isEmpty()) {
            return;
        }

        AiCommentaryResponse commentary = message.commentary();

        for (var entry : matchConnections.entrySet()) {

            ClientConnection connection = entry.getValue();

            synchronized (connection) {

                if (!connection.session.isOpen()) {
                    remove(connection.session, matchId);
                    continue;
                }

                // A commentary event may arrive from both replay and Redis.
                if (connection.deliveredCommentaryIds.contains(commentary.id())) {
                    continue;
                }

                if (connection.commentaryReplaying) {

                    connection.pendingCommentary.putIfAbsent(
                            commentary.sequence(),
                            message
                    );

                    if (connection.pendingCommentary.size() > MAX_PENDING_EVENTS) {
                        close(connection);
                    }

                    continue;
                }

                try {
                    sendCommentary(connection, message);
                } catch (IOException exception) {
                    close(connection);
                }
            }
        }

        removeEmptyMatch(matchConnections, matchId);
    }

    public void completeCommentaryReplay(
            String sessionId,
            UUID matchId,
            List<AiCommentaryWebSocketMessage> historicalCommentary
    ) throws IOException {

        ClientConnection connection = find(sessionId, matchId);

        if (connection == null) {
            return;
        }

        synchronized (connection) {

            if (!connection.commentaryReplaying) {
                return;
            }

            /*
             * Merge historical commentary and live commentary received
             * during replay into a sequence-ordered temporary map.
             *
             * This map is separate from the bounded live-event buffer.
             */
            TreeMap<Long, AiCommentaryWebSocketMessage> replay =
                    new TreeMap<>();

            for (AiCommentaryWebSocketMessage message : historicalCommentary) {

                AiCommentaryResponse commentary = message.commentary();

                if (commentary.sequence() <= connection.lastSentCommentarySeq) {
                    continue;
                }

                if (connection.deliveredCommentaryIds.contains(commentary.id())) {
                    continue;
                }

                replay.putIfAbsent(commentary.sequence(), message);
            }

            // Merge events received from Redis while history was loading.
            for (Map.Entry<Long, AiCommentaryWebSocketMessage> entry
                    : connection.pendingCommentary.entrySet()) {

                AiCommentaryResponse commentary = entry.getValue().commentary();

                if (connection.deliveredCommentaryIds.contains(commentary.id())) {
                    continue;
                }

                replay.putIfAbsent(entry.getKey(), entry.getValue());
            }

            connection.pendingCommentary.clear();

            // Send the merged commentary in ascending sequence order.
            for (AiCommentaryWebSocketMessage message : replay.values()) {
                sendCommentary(connection, message);
            }

            connection.commentaryReplaying = false;
        }
    }

    private void sendCommentary(
            ClientConnection connection,
            AiCommentaryWebSocketMessage message
    ) throws IOException {

        AiCommentaryResponse commentary = message.commentary();

        if (connection.deliveredCommentaryIds.contains(commentary.id())) {
            return;
        }

        String payload = objectMapper.writeValueAsString(message);

        connection.session.sendMessage(
                new TextMessage(payload)
        );

        // Mark delivered only after the send succeeds.
        connection.deliveredCommentaryIds.add(commentary.id());

        connection.lastSentCommentarySeq = Math.max(
                connection.lastSentCommentarySeq,
                commentary.sequence()
        );
    }

    private ClientConnection find(
            String sessionId,
            UUID matchId
    ) {
        var matchConnections = connections.get(matchId);

        if (matchConnections == null) {
            return null;
        }

        return matchConnections.get(sessionId);
    }

    public void remove(
            WebSocketSession session,
            UUID matchId
    ) {

        var matchConnections = connections.get(matchId);

        if (matchConnections == null) {
            return;
        }

        matchConnections.remove(session.getId());

        removeEmptyMatch(matchConnections, matchId);
    }

    private void removeEmptyMatch(
            ConcurrentHashMap<String, ClientConnection> matchConnections,
            UUID matchId
    ) {

        if (matchConnections.isEmpty()) {
            connections.remove(matchId, matchConnections);
        }
    }

    private void close(ClientConnection connection) {

        try {
            if (connection.session.isOpen()) {
                connection.session.close(CloseStatus.SERVICE_OVERLOAD);
            }
        } catch (IOException ignored) {
            // The connection is already unusable.
        } finally {
            remove(connection.session, connection.matchId);
        }
    }

    private static final class ClientConnection {

        private final WebSocketSession session;
        private final UUID matchId;

        private final TreeMap<Long, BallResponse> pendingBalls =
                new TreeMap<>();

        private final TreeMap<Long, AiCommentaryWebSocketMessage>
                pendingCommentary = new TreeMap<>();

        private final Set<UUID> deliveredCommentaryIds = new HashSet<>();

        private long lastSentSeq;
        private long lastSentCommentarySeq;

        private boolean replaying = true;
        private boolean commentaryReplaying = true;

        private ClientConnection(
                WebSocketSession session,
                UUID matchId,
                long since,
                long commentarySince
        ) {
            this.session = session;
            this.matchId = matchId;
            this.lastSentSeq = since;
            this.lastSentCommentarySeq = commentarySince;
        }
    }
}
