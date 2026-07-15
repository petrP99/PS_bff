package com.pers.bff.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.logout.RedirectServerLogoutSuccessHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;
import org.springframework.security.web.server.context.WebSessionServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import org.springframework.web.server.session.CookieWebSessionIdResolver;
import org.springframework.web.server.session.WebSessionIdResolver;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.Collection;
import java.util.List;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final String REGISTER_ACTION = "register";
    private static final String AUTO_REGISTER_PARAMETERS =
            "prompt=login&payflow_action=register";

    @Value("${app.front-url:http://localhost:5173}")
    private String frontUrl;

    @Value("${app.keycloak-logout-url:http://localhost:8081/realms/psproject/protocol/openid-connect/logout}")
    private String keycloakLogoutUrl;

    @Value("${app.session-cookie-secure:true}")
    private boolean sessionCookieSecure;

    @Value("${app.session-cookie-same-site:None}")
    private String sessionCookieSameSite;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            ReactiveClientRegistrationRepository clientRegistrationRepository
    ) {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
//                .csrf(csrf -> csrf
//                        .csrfTokenRepository(CookieServerCsrfTokenRepository.withHttpOnlyFalse())
//                        .csrfTokenRequestHandler(new XorServerCsrfTokenRequestAttributeHandler()))
//                .addFilterAfter(new CsrfCookieWebFilter(), SecurityWebFiltersOrder.CSRF)
                .securityContextRepository(new WebSessionServerSecurityContextRepository())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .authenticationEntryPoint(new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED))
                )
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers("/actuator/health", "/actuator/prometheus").permitAll()
                        .pathMatchers("/login/**", "/oauth2/**", "/logout", "/css/**", "/js/**", "/images/**", "/favicon.ico").permitAll()
                        .anyExchange().authenticated())
                .oauth2Login(oauth2 -> oauth2
                        .authorizationRequestResolver(
                                authorizationRequestResolver(clientRegistrationRepository))
                        .authenticationSuccessHandler(customAuthenticationSuccessHandler()))
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessHandler(keycloakLogoutSuccessHandler()));
        return http.build();
    }

    private ServerOAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ReactiveClientRegistrationRepository clientRegistrationRepository
    ) {
        DefaultServerOAuth2AuthorizationRequestResolver delegate =
                new DefaultServerOAuth2AuthorizationRequestResolver(clientRegistrationRepository);

        return new ServerOAuth2AuthorizationRequestResolver() {
            @Override
            public Mono<OAuth2AuthorizationRequest> resolve(ServerWebExchange exchange) {
                return addKeycloakAction(exchange, delegate.resolve(exchange));
            }

            @Override
            public Mono<OAuth2AuthorizationRequest> resolve(
                    ServerWebExchange exchange,
                    String clientRegistrationId
            ) {
                return addKeycloakAction(
                        exchange,
                        delegate.resolve(exchange, clientRegistrationId)
                );
            }
        };
    }

    private Mono<OAuth2AuthorizationRequest> addKeycloakAction(
            ServerWebExchange exchange,
            Mono<OAuth2AuthorizationRequest> authorizationRequest
    ) {
        String action = exchange.getRequest().getQueryParams().getFirst("action");
        if (!REGISTER_ACTION.equals(action)) {
            return authorizationRequest;
        }

        return authorizationRequest.map(request -> {
            String authorizationRequestUri = request.getAuthorizationRequestUri();
            String separator = authorizationRequestUri.contains("?") ? "&" : "?";

            return OAuth2AuthorizationRequest.from(request)
                    .authorizationRequestUri(
                            authorizationRequestUri + separator + AUTO_REGISTER_PARAMETERS)
                    .build();
        });
    }

    @Bean
    public org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler customAuthenticationSuccessHandler() {
        return (webFilterExchange, authentication) -> {
            Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();

            String redirectUrl = frontUrl;

            for (GrantedAuthority authority : authorities) {
                String role = authority.getAuthority();
                if ("ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role)) {
                    redirectUrl = frontUrl + "/admin";
                    break;
                }
            }
            org.springframework.http.server.reactive.ServerHttpResponse response = webFilterExchange.getExchange().getResponse();
            response.setStatusCode(org.springframework.http.HttpStatus.FOUND);
            response.getHeaders().setLocation(URI.create(redirectUrl));
            return Mono.empty();
        };
    }

    @Bean
    public ServerLogoutSuccessHandler keycloakLogoutSuccessHandler() {
        RedirectServerLogoutSuccessHandler handler = new RedirectServerLogoutSuccessHandler();
        handler.setLogoutSuccessUrl(URI.create(
                        keycloakLogoutUrl +
                        "?post_logout_redirect_uri=" + frontUrl + "/home" +
                        "&client_id=psproject-frontend"
        ));
        return handler;
    }

    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(frontUrl));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public WebSessionIdResolver webSessionIdResolver() {
        CookieWebSessionIdResolver resolver = new CookieWebSessionIdResolver();
        resolver.setCookieName("JSESSIONID");
        resolver.addCookieInitializer((cookie) -> {
            cookie.httpOnly(true);
            cookie.secure(sessionCookieSecure);
            cookie.sameSite(sessionCookieSameSite);
            cookie.path("/");
        });
        return resolver;
    }

    private static class CsrfCookieWebFilter implements WebFilter {
        @Override
        public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
            return exchange.<Mono<CsrfToken>>getAttribute(CsrfToken.class.getName())
                    .doOnNext(token -> {
                    })
                    .then(chain.filter(exchange));
        }
    }

}
