package com.immogest.ms.apigateway.filter;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * S-14 : Limitation de debit sur l'API Gateway (100 req/min/utilisateur par defaut).
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    public static final String HEADER_LIMIT = "X-RateLimit-Limit";
    public static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    public static final String HEADER_RETRY_AFTER = "Retry-After";

    private final int requestsPerMinute;
    private final Clock clock;
    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(
        @Value("${immogest.rate-limit.requests-per-minute:100}") int requestsPerMinute
    ) {
        this(requestsPerMinute, Clock.systemUTC());
    }

    public RateLimitFilter(int requestsPerMinute, Clock clock) {
        this.requestsPerMinute = requestsPerMinute > 0 ? requestsPerMinute : 100;
        this.clock = clock;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
            .map(SecurityContext::getAuthentication)
            .filter(auth -> auth != null && auth.isAuthenticated() && auth.getName() != null && !auth.getName().isBlank())
            .map(auth -> "user:" + auth.getName())
            .defaultIfEmpty("ip:" + resolveClientIp(exchange))
            .flatMap(key -> {
                long currentMinute = clock.instant().getEpochSecond() / 60L;
                WindowCounter counter = counters.compute(key, (k, existing) -> {
                    if (existing == null || existing.minute != currentMinute) {
                        return new WindowCounter(currentMinute);
                    }
                    return existing;
                });

                int count = counter.count.incrementAndGet();
                int remaining = Math.max(0, requestsPerMinute - count);
                exchange.getResponse().getHeaders().set(HEADER_LIMIT, String.valueOf(requestsPerMinute));
                exchange.getResponse().getHeaders().set(HEADER_REMAINING, String.valueOf(remaining));

                if (count > requestsPerMinute) {
                    exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                    exchange.getResponse().getHeaders().set(HEADER_RETRY_AFTER, "60");
                    return exchange.getResponse().setComplete();
                }
                return chain.filter(exchange);
            });
    }

    @Override
    public int getOrder() {
        return 0;
    }

    private String resolveClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        InetSocketAddress remote = exchange.getRequest().getRemoteAddress();
        if (remote != null && remote.getAddress() != null) {
            return remote.getAddress().getHostAddress();
        }
        return "anonymous";
    }

    private static final class WindowCounter {
        final long minute;
        final AtomicInteger count = new AtomicInteger(0);

        WindowCounter(long minute) {
            this.minute = minute;
        }
    }
}
