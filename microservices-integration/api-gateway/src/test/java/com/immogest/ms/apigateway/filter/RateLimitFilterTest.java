package com.immogest.ms.apigateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class RateLimitFilterTest {

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advanceSeconds(long seconds) {
            instant = instant.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    private MockServerWebExchange exchange(String ip) {
        return MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/maintenance/prestataires")
                .remoteAddress(new InetSocketAddress(ip, 12345))
                .build());
    }

    private void callAsUser(RateLimitFilter filter, String user, AtomicInteger downstream) {
        var auth = new UsernamePasswordAuthenticationToken(
            user, null, List.of(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")));
        filter.filter(exchange("10.0.0.1"), ex -> {
                downstream.incrementAndGet();
                return Mono.empty();
            })
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth))
            .block();
    }

    @Test
    void limitReachedReturns429WithRetryAfter() {
        var clock = new MutableClock(Instant.parse("2026-12-27T18:00:30Z"));
        var filter = new RateLimitFilter(3, clock);
        var downstream = new AtomicInteger();

        callAsUser(filter, "user_a", downstream);
        callAsUser(filter, "user_a", downstream);
        callAsUser(filter, "user_a", downstream);
        assertEquals(3, downstream.get());

        var auth = new UsernamePasswordAuthenticationToken(
            "user_a", null, List.of(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE")));
        ServerWebExchange blocked = exchange("10.0.0.1");
        filter.filter(blocked, ex -> {
                downstream.incrementAndGet();
                return Mono.empty();
            })
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth))
            .block();

        assertEquals(3, downstream.get(), "la requete au-dela de la limite ne traverse pas");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getResponse().getStatusCode());
        assertEquals("30", blocked.getResponse().getHeaders().getFirst(RateLimitFilter.HEADER_RETRY_AFTER));
        assertEquals("3", blocked.getResponse().getHeaders().getFirst(RateLimitFilter.HEADER_LIMIT));
        assertEquals("0", blocked.getResponse().getHeaders().getFirst(RateLimitFilter.HEADER_REMAINING));
    }

    @Test
    void limitIsPerUserAndResetsNextMinute() {
        var clock = new MutableClock(Instant.parse("2026-12-27T18:00:10Z"));
        var filter = new RateLimitFilter(2, clock);
        var downstream = new AtomicInteger();

        callAsUser(filter, "user_a", downstream);
        callAsUser(filter, "user_a", downstream);
        callAsUser(filter, "user_a", downstream);
        assertEquals(2, downstream.get());

        callAsUser(filter, "user_b", downstream);
        assertEquals(3, downstream.get(), "un autre utilisateur a son propre compteur");

        clock.advanceSeconds(60);
        callAsUser(filter, "user_a", downstream);
        assertEquals(4, downstream.get(), "nouvelle fenetre d'une minute");
    }

    @Test
    void anonymousFallsBackToClientIpIgnoringForwardedFor() {
        var clock = new MutableClock(Instant.parse("2026-12-27T18:00:10Z"));
        var filter = new RateLimitFilter(1, clock);
        var downstream = new AtomicInteger();

        ServerWebExchange first = MockServerWebExchange.from(
            MockServerHttpRequest.get("/actuator/health")
                .remoteAddress(new InetSocketAddress("10.0.0.9", 12345))
                .header("X-Forwarded-For", "1.2.3.4")
                .build());
        filter.filter(first, ex -> {
            downstream.incrementAndGet();
            return Mono.empty();
        }).block();
        assertNull(first.getResponse().getStatusCode());

        ServerWebExchange second = MockServerWebExchange.from(
            MockServerHttpRequest.get("/actuator/health")
                .remoteAddress(new InetSocketAddress("10.0.0.9", 12345))
                .header("X-Forwarded-For", "5.6.7.8")
                .build());
        filter.filter(second, ex -> {
            downstream.incrementAndGet();
            return Mono.empty();
        }).block();

        assertEquals(1, downstream.get(), "X-Forwarded-For falsifie ne contourne pas la limite IP");
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, second.getResponse().getStatusCode());
        assertNotNull(second.getResponse().getHeaders().getFirst(RateLimitFilter.HEADER_RETRY_AFTER));
    }
}
