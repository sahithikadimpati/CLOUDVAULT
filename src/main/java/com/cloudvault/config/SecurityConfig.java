package com.cloudvault.config;

import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.UserAccountRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.time.Instant;
import java.util.Locale;

@Configuration
public class SecurityConfig {

    @Value("${CLOUDVAULT_SECURITY_USERNAME}")
    private String adminUsername;

    @Value("${CLOUDVAULT_SECURITY_PASSWORD}")
    private String adminPassword;

    @Value("${cloudvault.rate-limit.enabled:false}")
    private boolean rateLimitEnabled;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(
            UserAccountRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {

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
    public DaoAuthenticationProvider authenticationProvider(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter authoritiesConverter =
                new JwtGrantedAuthoritiesConverter();

        authoritiesConverter.setAuthoritiesClaimName("roles");
        authoritiesConverter.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(
                authoritiesConverter
        );

        return converter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            DaoAuthenticationProvider authenticationProvider,
            JwtAuthenticationConverter jwtAuthenticationConverter
    ) throws Exception {

        RequestMatcher basicAuthenticationCsrfMatcher = request -> {

            String method = request.getMethod();

            boolean unsafeMethod =
                    !HttpMethod.GET.matches(method)
                            && !HttpMethod.HEAD.matches(method)
                            && !HttpMethod.OPTIONS.matches(method)
                            && !HttpMethod.TRACE.matches(method);

            String authorization =
                    request.getHeader("Authorization");

            boolean usesBasicAuthentication =
                    authorization != null
                            && authorization.regionMatches(
                            true, 0, "Basic ", 0, 6
                    );

            return unsafeMethod && usesBasicAuthentication;
        };

        CookieCsrfTokenRepository csrfTokenRepository =
                CookieCsrfTokenRepository.withHttpOnlyFalse();

        CsrfTokenRequestAttributeHandler csrfRequestHandler =
                new CsrfTokenRequestAttributeHandler();

        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfRequestHandler)
                        .requireCsrfProtectionMatcher(
                                basicAuthenticationCsrfMatcher
                        )
                )

                .authenticationProvider(authenticationProvider)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .addFilterBefore(
                        new RateLimitFilter(rateLimitEnabled),
                        BasicAuthenticationFilter.class
                )

                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                "/api/auth/register",
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/api/csrf"
                        ).permitAll()

                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**"
                        ).permitAll()

                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**",
                                "/v3/api-docs.yaml"
                        ).permitAll()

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
                                            "{\"timestamp\":\"" + Instant.now()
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
                                            "{\"timestamp\":\"" + Instant.now()
                                                    + "\",\"status\":403,"
                                                    + "\"error\":\"Forbidden\","
                                                    + "\"message\":\"You do not have permission to access this resource\"}"
                                    );
                                }
                        )
                )

                .httpBasic(Customizer.withDefaults())

                .oauth2ResourceServer(oauth2 ->
                        oauth2.jwt(jwt ->
                                jwt.jwtAuthenticationConverter(
                                        jwtAuthenticationConverter
                                )
                        )
                );

        return http.build();
    }
}