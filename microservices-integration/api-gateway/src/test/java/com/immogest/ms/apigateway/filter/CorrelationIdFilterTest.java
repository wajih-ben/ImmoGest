package com.immogest.ms.apigateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

class CorrelationIdFilterTest {

    @Test
    void generatesIdAndPropagatesToDownstreamAndResponse() {
        var filter = new CorrelationIdFilter();
        var exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/rents").build());
        var downstreamHeader = new AtomicReference<String>();

        filter.filter(exchange, ex -> {
            downstreamHeader.set(ex.getRequest().getHeaders()
                .getFirst(CorrelationIdFilter.CORRELATION_HEADER));
            return Mono.empty();
        }).block();

        String responseHeader = exchange.getResponse().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_HEADER);
        assertNotNull(responseHeader);
        assertTrue(!responseHeader.isBlank());
        assertEquals(responseHeader, downstreamHeader.get());
    }

    @Test
    void preservesExistingId() {
        var filter = new CorrelationIdFilter();
        var exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/rents")
                .header(CorrelationIdFilter.CORRELATION_HEADER, "corr-test-123")
                .build());
        var downstreamHeader = new AtomicReference<String>();

        filter.filter(exchange, ex -> {
            downstreamHeader.set(ex.getRequest().getHeaders()
                .getFirst(CorrelationIdFilter.CORRELATION_HEADER));
            return Mono.empty();
        }).block();

        assertEquals("corr-test-123", downstreamHeader.get());
        assertEquals("corr-test-123", exchange.getResponse().getHeaders()
            .getFirst(CorrelationIdFilter.CORRELATION_HEADER));
    }
}
