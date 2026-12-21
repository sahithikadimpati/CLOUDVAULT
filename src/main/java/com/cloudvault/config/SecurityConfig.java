package com.cloudvault.config;

import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.UserAccountRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;

import java.time.Instant;
import java.util.Locale;

@Configuration
public class SecurityConfig {

    @Value("${CLOUDVAULT_SECURITY_USERNAME}")
    private String adminUsername;

    @Value("${CLOUDVAULT_SECURITY_PASSWORD}")
    private String adminPassword;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            UserAccountRepository userRepository,
            PasswordEncoder passwordEncoder) {

        String normalizedAdminUsername =
                adminUsername.trim().toLowerCase(Locale.ROOT);

        UserDetails admin = User.builder()
                .username(normalizedAdminUsername)
                .password(passwordEncoder.encode(adminPassword))
                .roles("ADMIN")
                .build();

        return username -> {

            String normalizedUsername =
                    username.trim().toLowerCase(Locale.ROOT);

            if (normalizedUsername.equals(normalizedAdminUsername)) {
                return admin;
            }

            UserAccount account = userRepository
                    .findByUsernameIgnoreCase(normalizedUsername)
                    .orElseThrow(() ->
                            new UsernameNotFoundException(
                                    "Invalid username or password"
                            )
                    );

            return User.builder()
                    .username(account.getUsername())
                    .password(account.getPasswordHash())
                    .roles(account.getRole().name())
                    .disabled(!account.isEnabled())
                    .build();
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Public registration endpoint
                        .requestMatchers(
                                "/api/auth/register"
                        ).permitAll()

                        // Public health endpoint for monitoring
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()

                        // Everything else requires authentication
                        .anyRequest().authenticated()
                )

                .exceptionHandling(exceptions -> exceptions

                        .authenticationEntryPoint(
                                (request, response, exception) -> {

                                    response.setStatus(
                                            HttpStatus.UNAUTHORIZED.value()
                                    );

                                    response.setContentType(
                                            MediaType.APPLICATION_JSON_VALUE
                                    );

                                    response.getWriter().write(
                                            "{\"timestamp\":\""
                                                    + Instant.now()
                                                    + "\",\"status\":401,"
                                                    + "\"error\":\"Unauthorized\","
                                                    + "\"message\":\"Authentication is required\"}"
                                    );
                                }
                        )

                        .accessDeniedHandler(
                                (request, response, exception) -> {

                                    response.setStatus(
                                            HttpStatus.FORBIDDEN.value()
                                    );

                                    response.setContentType(
                                            MediaType.APPLICATION_JSON_VALUE
                                    );

                                    response.getWriter().write(
                                            "{\"timestamp\":\""
                                                    + Instant.now()
                                                    + "\",\"status\":403,"
                                                    + "\"error\":\"Forbidden\","
                                                    + "\"message\":\"You do not have permission to access this resource\"}"
                                    );
                                }
                        )
                )

                .httpBasic(Customizer.withDefaults());

        return http.build();
    }
}