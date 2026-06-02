package com.pers.bff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class BffApplication {

    public static void main(String[] args) {
        SpringApplication.run(BffApplication.class, args);
    }

//    /**
//     * Альтернативная программная настройка маршрута (дублирует application.yml для наглядности).
//     */
//    @Bean
//    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
//        return builder.routes()
//                .route("backend-api", r -> r
//                        .path("/api/**")
//                        .filters(f -> f
//                                .tokenRelay()
//                                .stripPrefix(1)
//                        )
//                        .uri("http://localhost:8080")
//                )
//                .build();
//    }
}