package com.immogest.ms.apigateway.filter;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Propage ou genere l'en-tete X-Correlation-Id sur toutes les requetes
 * traversant l'API Gateway (F-27) : transmis aux services aval via la
 * requete mutee et renvoye au client dans la reponse. WebFilter en
 * premiere position pour couvrir aussi les reponses 401 de la chaine de
 * securite et les endpoints locaux (actuator), pas seulement les routes.
 */
@Component
public class CorrelationIdFilter implements WebFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);
    public static final String CORRELATION_HEADER = "X-Correlation-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String existing = sanitize(exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER));
        String correlationId = existing != null ? existing : UUID.randomUUID().toString();
        long start = System.nanoTime();

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
            .header(CORRELATION_HEADER, correlationId)
            .build();

        exchange.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);
        return chain.filter(exchange.mutate().request(mutatedRequest).build())
            .doFinally(signal -> {
                long durationMs = (System.nanoTime() - start) / 1_000_000;
                int status = exchange.getResponse().getStatusCode() == null
                        ? 0 : exchange.getResponse().getStatusCode().value();
                MDC.put("correlationId", correlationId);
                try {
                    log.info("http_request method={} path={} status={} durationMs={}",
                            exchange.getRequest().getMethod(),
                            exchange.getRequest().getPath().value(), status, durationMs);
                } finally {
                    MDC.remove("correlationId");
                }
            });
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    static String sanitize(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.length() <= 64 && trimmed.matches("[A-Za-z0-9._-]+") ? trimmed : null;
    }
}
