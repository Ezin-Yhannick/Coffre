package com.example.mfa.config;

import com.example.mfa.qr.QrHandshakeInterceptor;
import com.example.mfa.qr.QrWebSocketHandler;
import java.util.Objects;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final QrWebSocketHandler qrWebSocketHandler;
    private final QrHandshakeInterceptor qrHandshakeInterceptor;

    public WebSocketConfig(
            QrWebSocketHandler qrWebSocketHandler,
            QrHandshakeInterceptor qrHandshakeInterceptor) {
        this.qrWebSocketHandler = Objects.requireNonNull(
                qrWebSocketHandler, "qrWebSocketHandler must not be null");
        this.qrHandshakeInterceptor = Objects.requireNonNull(
                qrHandshakeInterceptor, "qrHandshakeInterceptor must not be null");
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(qrWebSocketHandler, "/ws/qr")
                .addInterceptors(qrHandshakeInterceptor);
    }
}
