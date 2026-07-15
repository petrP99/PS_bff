package com.pers.bff.config;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class TraceResponseHeaderFilter implements WebFilter {

    private static final String TRACE_ID_HEADER = "X-Trace-Id";

    private final Tracer tracer;

    public TraceResponseHeaderFilter(Tracer tracer) {
        this.tracer = tracer;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        addTraceId(exchange);
        exchange.getResponse().beforeCommit(() -> {
            addTraceId(exchange);
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    private void addTraceId(ServerWebExchange exchange) {
        Span span = tracer.currentSpan();
        if (span != null) {
            exchange.getResponse().getHeaders().set(TRACE_ID_HEADER, span.context().traceId());
        }
    }
}
