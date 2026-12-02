package com.splitotp.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitotp.exception.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.util.HttpSessionMutexListener;

import java.io.IOException;
import java.time.Clock;
import java.util.List;

@Configuration
public class SecurityConfig {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    HttpSessionMutexListener sessionMutexListener() {
        return new HttpSessionMutexListener();
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokens() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens)));
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, ObjectMapper mapper, SecurityContextRepository contexts,
                                 CsrfTokenRepository csrfTokens, Environment environment) throws Exception {
        if (environment.acceptsProfiles(Profiles.of("real"))) {
            http.requiresChannel(channel -> channel.anyRequest().requiresSecure());
        }
        return http
                .addFilterBefore(new AuthSessionFilter(), SecurityContextHolderFilter.class)
                .authorizeHttpRequests(rules -> rules
                        .requestMatchers("/", "/index.html", "/otp.html", "/register.html", "/css/**", "/js/**",
                                "/api/auth/csrf", "/api/auth/login", "/api/auth/status",
                                "/api/registration/**", "/api/otp/verify", "/api/otp/resend", "/api/otp/mock-inbox", "/error").permitAll()
                        .anyRequest().authenticated())
                .securityContext(context -> context.securityContextRepository(contexts))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .requestCache(cache -> cache.disable())
                .headers(headers -> headers.contentSecurityPolicy(policy -> policy.policyDirectives(
                        "default-src 'self'; object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'")))
                .logout(logout -> logout.logoutUrl("/api/auth/logout").deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) -> {
                            if ((request.getContextPath() + "/dashboard.html").equals(request.getRequestURI())) {
                                response.sendRedirect(request.getContextPath() + "/");
                                return;
                            }
                            error(mapper, response, 401, "AUTHENTICATION_REQUIRED", "Sign in to continue.");
                        })
                        .accessDeniedHandler((request, response, failure) ->
                                error(mapper, response, 403, "ACCESS_DENIED", "Access denied or CSRF token invalid.")))
                .build();
    }

    private void error(ObjectMapper mapper, HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ApiError(code, message));
    }
}
