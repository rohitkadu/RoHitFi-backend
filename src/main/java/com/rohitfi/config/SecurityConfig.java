package com.rohitfi.config;

import lombok.RequiredArgsConstructor;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // 1. DISABLE CSRF (Not needed for stateless JWT)
            .csrf(AbstractHttpConfigurer::disable)
            
            // 2. ENABLE CORS (Connects to the corsConfigurationSource Bean below)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            
            // 3. STATELESS SESSIONS
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // Missing or invalid authentication should request login, not report forbidden.
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, authException) ->
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED)
                )
            )
            
            .authorizeHttpRequests(auth -> auth
                // Public endpoints
                .requestMatchers(
                    "/",
                    "/api/auth/**",
                    "/api/health",
                    "/ping",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/v3/api-docs/**",
                    "/v3/api-docs.yaml",
                    "/actuator/**"
                ).permitAll()
                
                // Allow Preflight (OPTIONS) requests from the frontend browser
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                
                // Manager only
                .requestMatchers("/api/manager/**").hasAuthority("ROLE_MANAGER")
                .requestMatchers(HttpMethod.PUT, "/api/kyc/*/verify").hasAuthority("ROLE_MANAGER")
                .requestMatchers(
                    "/api/customers/**",
                    "/api/accounts/**",
                    "/api/cards/**",
                    "/api/transactions/**",
                    "/api/investments/**",
                    "/api/loans/**",
                    "/api/kyc",
                    "/api/kyc/me"
                ).hasAuthority("ROLE_CUSTOMER")
                
                // Everything else needs login
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterAfter(new RequestLoggingFilter(), JwtAuthFilter.class);

        return http.build();
    }

    /**
     * Global CORS Configuration for Frontend Integration
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        
        // Allows frontend origins (localhost, Vercel, etc.) while permitting credentials
        configuration.setAllowedOriginPatterns(List.of("*")); 
        
        // Allow all standard HTTP methods including OPTIONS for preflight
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        
        // Whitelist all headers the frontend sends (CRITICAL: Idempotency-Key included)
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key", "Accept"));
        
        // Required for the browser to allow passing the JWT Bearer token
        configuration.setAllowCredentials(true); 
        
        // Expose headers so the frontend Axios/Fetch can read them from the response
        configuration.setExposedHeaders(List.of("Authorization"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // Apply this configuration globally to all API routes
        source.registerCorsConfiguration("/**", configuration); 
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}