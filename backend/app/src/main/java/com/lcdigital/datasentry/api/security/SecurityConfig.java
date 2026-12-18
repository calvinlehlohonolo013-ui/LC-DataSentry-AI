
package com.lcdigital.datasentry.api.security;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Central security configuration for the LC DataSentry AI API.
 * Uses stateless JWT authentication and allows the local frontend.
 */
@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    /**
     * Allows requests from the local development frontend.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(List.of(
            "http://localhost:5500",
            "http://127.0.0.1:5500",
            "https://appassets.androidplatform.net",
            "https://calvinlehlohonolo013-ui.github.io"
        ));

        configuration.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
        ));

        configuration.setAllowedHeaders(List.of(
            HttpHeaders.AUTHORIZATION,
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ACCEPT
        ));

        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source =
            new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    /**
     * Defines API access permissions for each user role.
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            .csrf(csrf -> csrf.disable())

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            .authorizeHttpRequests(auth -> auth

                // Public authentication and health endpoints.
                .requestMatchers("/api/platform/payments/stripe-webhook").permitAll()
                .requestMatchers(
                    "/api/auth/register",
                    "/api/auth/login",
                    "/api/health"
                ).permitAll()

                // Allow browser preflight requests.
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // Administrator-only endpoints.
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                // Dataset management access.
                .requestMatchers("/api/management/datasets/**")
                    .hasAnyRole("ADMIN", "ANALYST", "VIEWER")

                // Audit dashboard access.
                .requestMatchers("/api/audit/**")
                    .hasAnyRole("ADMIN", "ANALYST")

                // Dataset upload and analysis permissions.
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/datasets/upload",
                    "/api/datasets/*/analyze"
                ).hasAnyRole("ADMIN", "ANALYST")

                // Dataset reading permissions.
                .requestMatchers(HttpMethod.GET, "/api/datasets/**")
                    .hasAnyRole("ADMIN", "ANALYST", "VIEWER")

                // All other endpoints require authentication.
                .anyRequest().authenticated()
            )

            // Apply JWT authentication before username/password authentication.
            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
