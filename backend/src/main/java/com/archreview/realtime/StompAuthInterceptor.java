package com.archreview.realtime;

import com.archreview.config.SecurityConfig;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.stereotype.Component;

/**
 * Authenticates the STOMP CONNECT frame with the same JWT the REST API uses, and limits
 * subscriptions: the staff topic is for reviewers and admins, everyone else gets only
 * their own user queue.
 */
@Component
public class StompAuthInterceptor implements ChannelInterceptor {
    private final JwtDecoder jwtDecoder;
    private final JwtAuthenticationConverter converter;

    public StompAuthInterceptor(JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
        this.converter = SecurityConfig.jwtAuthenticationConverter();
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new AccessDeniedException("Missing bearer token");
            }
            try {
                accessor.setUser(converter.convert(jwtDecoder.decode(header.substring(7))));
            } catch (JwtException e) {
                throw new AccessDeniedException("Invalid token");
            }
        } else if (command == StompCommand.SUBSCRIBE) {
            Authentication user = (Authentication) accessor.getUser();
            String destination = accessor.getDestination();
            if (user == null || destination == null) {
                throw new AccessDeniedException("Not connected");
            }
            boolean staff = user.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_REVIEWER") || a.getAuthority().equals("ROLE_ADMIN"));
            boolean allowed = destination.equals("/user" + RealtimePublisher.USER_QUEUE)
                    || (staff && destination.equals(RealtimePublisher.STAFF_TOPIC));
            if (!allowed) {
                throw new AccessDeniedException("Not allowed to subscribe to " + destination);
            }
        } else if (command == StompCommand.SEND) {
            throw new AccessDeniedException("This socket is receive-only");
        }
        return message;
    }
}
