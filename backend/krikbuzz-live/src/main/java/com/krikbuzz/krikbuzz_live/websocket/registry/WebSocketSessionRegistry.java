package com.krikbuzz.krikbuzz_live.websocket.registry;

import tools.jackson.databind.ObjectMapper;

import com.krikbuzz.krikbuzz_live.ai.commentary.dto.AiCommentaryWebSocketMessage;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatMessageResponse;
import com.krikbuzz.krikbuzz_live.chat.dto.ChatWebSocketMessage;
import com.krikbuzz.krikbuzz_live.match.api.dto.BallResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.List;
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
            long since
    ) {
        WebSocketSession decorated =
                new ConcurrentWebSocketSessionDecorator(
                        session,
                        SEND_TIME_LIMIT_MS,
                        SEND_BUFFER_SIZE_LIMIT
                );

        ClientConnection connection =
                new ClientConnection(decorated, matchId, since);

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

            for (BallResponse ball : historicalBalls) {
                if (ball.seq() > connection.lastSentSeq) {
                    connection.pending.put(ball.seq(), ball);
                }
            }

            connection.replaying = false;

            drainContiguous(connection);
        }
    }

    public void broadcast(BallResponse ball) {

        var matchConnections = connections.get(ball.matchId());

        if (matchConnections == null) {
            return;
        }

        for (ClientConnection connection : matchConnections.values()) {
            synchronized (connection) {

                if (connection.replaying) {

                    if (ball.seq() <= connection.lastSentSeq) {
                        continue;
                    }
                    
                    connection.pending.put(ball.seq(), ball);

                    if (connection.pending.size() > MAX_PENDING_EVENTS) {
                        close(connection);
                    }

                    continue;
                }

                connection.pending.put(ball.seq(), ball);

                try {
                    drainContiguous(connection);
                } catch (IOException exception) {
                    close(connection);
                }
            }
        }
    }

   
    private ClientConnection find(String sessionId, UUID matchId) {
        var matchConnections = connections.get(matchId);

        if (matchConnections == null) {
            return null;
        }

        return matchConnections.get(sessionId);
    }

    private void drainContiguous(ClientConnection connection)
            throws IOException {

        while (true) {
            long expectedSequence = connection.lastSentSeq + 1;

            BallResponse next = connection.pending.get(expectedSequence);

            if (next == null) {
                return;
            }

            send(connection, next);
            connection.pending.remove(expectedSequence);
            connection.lastSentSeq = expectedSequence;
        }
    }

    private void send(
            ClientConnection connection,
            BallResponse ball
    ) throws IOException {

        String payload = objectMapper.writeValueAsString(ball);

        connection.session.sendMessage(
                new TextMessage(payload)
        );
    }

    public void remove(WebSocketSession session, UUID matchId) {

        var matchConnections = connections.get(matchId);

        if (matchConnections == null) {
            return;
        }

        matchConnections.remove(session.getId());

        if (matchConnections.isEmpty()) {
            connections.remove(matchId, matchConnections);
        }
    }

    private void close(ClientConnection connection) {
        try {
            connection.session.close(CloseStatus.SERVICE_OVERLOAD);
        } catch (IOException ignored) {
            // The connection is already unusable.
        }

        remove(connection.session, connection.matchId);
    }

    private static final class ClientConnection {

        private final WebSocketSession session;
        private final UUID matchId;
        private final TreeMap<Long, BallResponse> pending =
                new TreeMap<>();

        private long lastSentSeq;
        private boolean replaying = true;

        private ClientConnection(
                WebSocketSession session,
                UUID matchId,
                long since
        ) {
            this.session = session;
            this.matchId = matchId;
            this.lastSentSeq = since;
        }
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
        } catch (RuntimeException exception) {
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
                    // Remove closed sessions from the registry to avoid memory leaks and unnecessary processing.
                    matchConnections.remove(entry.getKey(), connection);
                    continue;
                }

                try {
                    connection.session.sendMessage(textMessage);

                } catch (Exception exception) {

                    try{
                        if(connection.session.isOpen()){
                            connection.session.close(
                                org.springframework.web.socket.CloseStatus.SERVER_ERROR 
                            );
                        }
                    } catch (Exception closeException) {
                        // Ignore close exception
                    } finally {
                        matchConnections.remove(entry.getKey(), connection);
                    }

                    
                }
            }
        }

        if (matchConnections.isEmpty()) {
            connections.remove(matchId, matchConnections);
        }
    }

    public void broadcastCommentary(
            UUID matchId,
            AiCommentaryWebSocketMessage message
    ) {

        var matchConnections = connections.get(matchId);

        if (matchConnections == null || matchConnections.isEmpty()) {
            return;
        }

        String payload;

        try {
            payload = objectMapper.writeValueAsString(message);
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "Failed to serialize AI commentary",
                    exception
            );
        }

        TextMessage textMessage = new TextMessage(payload);

        for (var entry : matchConnections.entrySet()) {

            ClientConnection connection = entry.getValue();

            synchronized (connection) {

                if (!connection.session.isOpen()) {
                    matchConnections.remove(entry.getKey(), connection);
                    continue;
                }

                try {

                    connection.session.sendMessage(textMessage);

                } catch (Exception exception) {

                    try {
                        if (connection.session.isOpen()) {
                            connection.session.close(
                                    CloseStatus.SERVER_ERROR
                            );
                        }
                    } catch (Exception closeException) {
                        // Ignore close exception.
                    } finally {
                        matchConnections.remove(
                                entry.getKey(),
                                connection
                        );
                    }
                }
            }
        }

        if (matchConnections.isEmpty()) {
            connections.remove(matchId, matchConnections);
        }
    }
}