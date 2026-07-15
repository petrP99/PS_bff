package com.pers.bff.config;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.observation.DefaultServerRequestObservationConvention;
import org.springframework.http.server.reactive.observation.ServerRequestObservationContext;
import org.springframework.http.server.reactive.observation.ServerRequestObservationConvention;

@Configuration
public class ObservationConfig {

    @Bean
    ObservationPredicate skipSpringSecurityObservations() {
        return (name, context) ->
                !name.startsWith("spring.security")
                        && !context.getClass().getName().startsWith("org.springframework.security");
    }

    @Bean
    ServerRequestObservationConvention serverRequestObservationConvention() {
        return new DefaultServerRequestObservationConvention() {
            @Override
            public String getContextualName(ServerRequestObservationContext context) {
                return requestMethod(context) + " " + requestPath(context);
            }
        };
    }

    private static String requestMethod(ServerRequestObservationContext context) {
        HttpMethod method = context.getCarrier().getMethod();
        return method != null ? method.name() : "HTTP";
    }

    private static String requestPath(ServerRequestObservationContext context) {
        String pathPattern = context.getPathPattern();
        if (hasText(pathPattern)) {
            return pathPattern;
        }

        Object route = context.getAttributes().get(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (route instanceof Route gatewayRoute && hasText(gatewayRoute.getId())) {
            return "gateway:" + gatewayRoute.getId();
        }

        return normalizePath(context.getCarrier().getPath().pathWithinApplication().value());
    }

    private static String normalizePath(String path) {
        if (!hasText(path)) {
            return "/unknown";
        }
        return path
                .replaceAll("/[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}(?=/|$)", "/{id}")
                .replaceAll("/\\d+(?=/|$)", "/{id}");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
