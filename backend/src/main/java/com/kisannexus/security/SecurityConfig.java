package com.kisannexus.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
// Commented by agent, reason: Removed unused import after switching to csrf -> csrf.disable()
// import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
// End commented by agent
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final SessionCookieFilter sessionCookieFilter;

    public SecurityConfig(SessionCookieFilter sessionCookieFilter) {
        this.sessionCookieFilter = sessionCookieFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
// Commented by agent, reason: Replaced with lambda syntax to avoid nullability warnings, and added formLogin/httpBasic
//          .csrf(AbstractHttpConfigurer::disable)
//          .authorizeHttpRequests(auth -> auth
//              .requestMatchers("/", "/api/auth/otp/**").permitAll()
//              .anyRequest().authenticated()
//          );
// End commented by agent
            .csrf(csrf -> csrf.disable())
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/api/auth/otp/**",
                    "/api/auth/register",
                    "/api/auth/users/*/roles",
                    "/api/auth/login",
                    "/api/auth/logout",
                    "/api/auth/select-role"
                ).permitAll()
                .requestMatchers("/api/farmer/**").hasRole("FARMER")
                .anyRequest().authenticated()
            )
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"message\":\"Unauthorized\"}");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"message\":\"Forbidden\"}");
                })
            )
            .addFilterBefore(sessionCookieFilter, UsernamePasswordAuthenticationFilter.class)
            .formLogin(org.springframework.security.config.Customizer.withDefaults())
            .httpBasic(org.springframework.security.config.Customizer.withDefaults());

        return http.build();
    }
}
