package io.github.niceleeman.scalelab.auth.infra.config;


import io.github.niceleeman.scalelab.auth.infra.jwt.JwtAuthenticationEntryPoint;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtAuthenticationFilter;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtTokenProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtTokenProvider jwtTokenProvider,
            JwtAuthenticationEntryPoint authenticationEntryPoint
    ) throws Exception {
        http.csrf(csrf -> csrf.disable());

        http.sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
        );

        http.exceptionHandling(exception -> exception
                .authenticationEntryPoint(authenticationEntryPoint)
        );

        http.authorizeHttpRequests(request -> request
                .requestMatchers(HttpMethod.POST,
                        "/api/users/signup",
                        "/api/auth/login"
                ).permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/api/posts",
                        "/api/posts/{postId}",
                        "/api/posts/{postId}/comments"
                ).permitAll()
                .anyRequest().authenticated()
        );

        http.addFilterBefore(
                new JwtAuthenticationFilter(jwtTokenProvider, authenticationEntryPoint),
                UsernamePasswordAuthenticationFilter.class
        );

        return http.build();



    }
}
