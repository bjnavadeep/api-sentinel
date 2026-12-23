package com.apisentinel.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.*;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final LiveUpdates updates;
    public WebSocketConfig(LiveUpdates updates) { this.updates = updates; }

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        var handshake = new org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor();
        handshake.setCopyAllAttributes(false);
        handshake.setCopyHttpSessionId(true);
        registry.addHandler(updates, "/ws/updates").addInterceptors(handshake);
    }
}
