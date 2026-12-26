package com.krikbuzz.krikbuzz_live.websocket.auth;

import com.krikbuzz.krikbuzz_live.match.repository.MatchRepository;

import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import java.util.Map;
import java.util.UUID;

@Component
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    public static final String MATCH_ID = "matchId";
    public static final String SINCE = "since";
    public static final String USER_EMAIL = "userEmail";
    public static final String USER_ROLE = "userRole";
    public static final String COMMENTARY_SINCE = "commentarySince";

    private final JwtDecoder jwtDecoder;
    private final MatchRepository matchRepository;

    public WebSocketAuthInterceptor(
            JwtDecoder jwtDecoder,
            MatchRepository matchRepository
    ) {
        this.jwtDecoder = jwtDecoder;
        this.matchRepository = matchRepository;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {

        try {
            var queryParams = UriComponentsBuilder
                    .fromUri(request.getURI())
                    .build()
                    .getQueryParams();

            String matchIdValue = queryParams.getFirst("matchId");
            String sinceValue = queryParams.getFirst("since");

            if (matchIdValue == null || matchIdValue.isBlank()) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            UUID matchId = UUID.fromString(matchIdValue);

            long since = sinceValue == null
                    ? 0
                    : Long.parseLong(sinceValue);

            if (since < 0) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            var match = matchRepository.findById(matchId);

            if (match.isEmpty()) {
                response.setStatusCode(HttpStatus.NOT_FOUND);
                return false;
            }

            String commentarySinceValue =
                    queryParams.getFirst(COMMENTARY_SINCE);

            long commentarySince = commentarySinceValue == null
                    ? 0
                    : Long.parseLong(commentarySinceValue);

            if (commentarySince < 0
                    || commentarySince > match.get().getLastBallSeq()) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            if (since > match.get().getLastBallSeq()) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }

            String token = extractToken(request);

            if (token == null) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            Jwt jwt = jwtDecoder.decode(token);

            String email = jwt.getSubject();
            String role = jwt.getClaimAsString("role");

            if (email == null || email.isBlank()
                    || !("FAN".equals(role) || "ADMIN".equals(role))) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }

            attributes.put(MATCH_ID, matchId);
            attributes.put(SINCE, since);
            attributes.put(USER_EMAIL, email);
            attributes.put(USER_ROLE, role);
            attributes.put(COMMENTARY_SINCE, commentarySince);
            return true;

        } catch (IllegalArgumentException | JwtException exception) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    private String extractToken(ServerHttpRequest request) {

        String authorization = request.getHeaders()
                .getFirst("Authorization");

        if (authorization != null
                && authorization.startsWith("Bearer ")) {
            return authorization.substring(7);
        }

        // Browser clients can send a token using a WebSocket subprotocol.
        String protocols = request.getHeaders()
                .getFirst("Sec-WebSocket-Protocol");

        if (protocols == null) {
            return null;
        }

        for (String protocol : protocols.split(",")) {
            String value = protocol.trim();

            if (value.startsWith("bearer.")) {
                return value.substring("bearer.".length());
            }
        }

        return null;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
        // No post-handshake processing required.
    }
}