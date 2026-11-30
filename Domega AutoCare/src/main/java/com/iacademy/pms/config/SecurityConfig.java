package com.iacademy.pms.config;

import java.util.List;
import com.iacademy.pms.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return email -> users.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("User not found"));
    }
    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwt,
                                           SecurityErrorWriter errors) throws Exception {
        return http
                .csrf(csrf -> csrf.disable()) // Token is sent in a header, not an automatically sent cookie.
                .cors(cors -> {})
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(cache -> cache.disable())
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers("/docs", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        // Public website: the page itself, its assets, and read-only shop info.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico",
                                "/css/**", "/js/**", "/img/**").permitAll()
                        // Staff app files are public; the data they load still needs a token.
                        .requestMatchers(HttpMethod.GET, "/app", "/app/", "/app/**", "/vendor/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/public/**").permitAll()
                        // The website's booking form (rate-limited, see BookingRateLimiter).
                        .requestMatchers(HttpMethod.POST, "/api/public/bookings").permitAll()
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        // Any logged-in user may manage their own profile.
                        .requestMatchers("/api/users/me/**", "/api/users/me").authenticated()
                        // Shop data: staff may read the catalogue; only admins change prices, items and mechanics.
                        .requestMatchers(HttpMethod.GET, "/api/packages/**", "/api/service-items/**", "/api/mechanics/**")
                                .hasAnyRole("STAFF", "ADMIN")
                        .requestMatchers("/api/packages/**", "/api/service-items/**", "/api/mechanics/**").hasRole("ADMIN")
                        // Deleting customers or vehicles is an owner decision.
                        .requestMatchers(HttpMethod.DELETE, "/api/customers/**", "/api/vehicles/**").hasRole("ADMIN")
                        // Everything else under /api (customers, vehicles, appointments, payments...) is for staff.
                        .requestMatchers("/api/**").hasAnyRole("STAFF", "ADMIN")
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, error) -> errors.write(res, 401, "A valid Bearer token is required"))
                        .accessDeniedHandler((req, res, error) -> errors.write(res, 403, "You do not have permission for this action")))
                .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
    @Bean
    FilterRegistrationBean<JwtAuthenticationFilter> jwtRegistration(JwtAuthenticationFilter filter) {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false); // Run once, inside Spring Security, not as a second servlet filter.
        return registration;
    }
    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins}") List<String> origins) {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
