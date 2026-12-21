package com.krikbuzz.krikbuzz_live.websocket.config;

import com.krikbuzz.krikbuzz_live.websocket.auth.WebSocketAuthInterceptor;
import com.krikbuzz.krikbuzz_live.websocket.handler.MatchWebSocketHandler;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MatchWebSocketHandler matchWebSocketHandler;
    private final WebSocketAuthInterceptor authInterceptor;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            MatchWebSocketHandler matchWebSocketHandler,
            WebSocketAuthInterceptor authInterceptor,
            @Value("${app.websocket.allowed-origins:http://localhost:3000}")
            String[] allowedOrigins
    ) {
        this.matchWebSocketHandler = matchWebSocketHandler;
        this.authInterceptor = authInterceptor;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry
    ) {

        var handshakeHandler =
                new org.springframework.web.socket.server.support
                        .DefaultHandshakeHandler();

        handshakeHandler.setSupportedProtocols("krikbuzz");
        registry.addHandler(matchWebSocketHandler, "/ws")
                .addInterceptors(authInterceptor)
                .setAllowedOrigins(allowedOrigins)
                .setHandshakeHandler(
                        handshakeHandler
                )
                // .setAllowedOriginPatterns()
                ;
    }
}