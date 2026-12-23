package com.apisentinel.config;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LiveUpdates extends TextWebSocketHandler {
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();

    private Long owner(WebSocketSession session) {
        return session.getPrincipal() instanceof Authentication a && a.getPrincipal() instanceof WorkspaceUser u
            ? u.id() : null;
    }
    @Override public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        if (owner(session)==null) session.close(CloseStatus.POLICY_VIOLATION);
        else sessions.add(session);
    }
    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) { sessions.remove(session); }
    @Override public void handleTransportError(WebSocketSession session, Throwable exception) throws IOException {
        sessions.remove(session); session.close();
    }
    public void closeHttpSession(String id) {
        for(var session:sessions) {
            if(id.equals(session.getAttributes().get(HttpSessionHandshakeInterceptor.HTTP_SESSION_ID_ATTR_NAME))) {
                sessions.remove(session);
                try { synchronized(session) { session.close(CloseStatus.NORMAL); } } catch(IOException ignored) {}
            }
        }
    }
    public void publish(Long userId) {
        for (var session : sessions) {
            if (!userId.equals(owner(session))) continue;
            try {
                synchronized (session) {
                    if (session.isOpen()) session.sendMessage(new TextMessage("{\"event\":\"refresh\"}"));
                    else sessions.remove(session);
                }
            } catch (IOException | IllegalStateException ex) {
                sessions.remove(session);
                try { session.close(); } catch (IOException ignored) {}
            }
        }
    }
}
