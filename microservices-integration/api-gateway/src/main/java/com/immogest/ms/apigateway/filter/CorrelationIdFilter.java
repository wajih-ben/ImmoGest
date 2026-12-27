package com.immogest.ms.apigateway.filter;

import java.util.UUID;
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

    public static final String CORRELATION_HEADER = "X-Correlation-Id";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String existing = exchange.getRequest().getHeaders().getFirst(CORRELATION_HEADER);
        String correlationId = (existing != null && !existing.isBlank())
            ? existing.trim()
            : UUID.randomUUID().toString();

        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
            .header(CORRELATION_HEADER, correlationId)
            .build();

        exchange.getResponse().getHeaders().set(CORRELATION_HEADER, correlationId);
        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
