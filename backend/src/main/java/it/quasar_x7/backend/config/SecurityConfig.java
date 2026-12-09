// backend/src/main/java/it/quasar_x7/backend/config/SecurityConfig.java
package it.quasar_x7.backend.config;

import it.quasar_x7.backend.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;

    // Iniezione delle dipendenze tramite costruttore
    public SecurityConfig(JwtAuthenticationFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            // 1. Disabilita CSRF (non necessario per API REST con JWT)
            .csrf(csrf -> csrf.disable())
            
            // 2. Session management: STATELESS (non creiamo sessioni HTTP, usiamo solo JWT)
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )

            // 3. Risposta 401 per richieste senza token o con token non valido
            .exceptionHandling(exception -> exception
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"Non autenticato\"}");
                })
            )

            // 4. Regole di autorizzazione
            .authorizeHttpRequests(auth -> auth
                // Dispatch interni /error (evita che un errore 500 diventi un falso 401)
                .requestMatchers("/error").permitAll()

                // Endpoint pubblico per il login (chiunque può chiamarlo)
                .requestMatchers("/api/v1/auth/login").permitAll()
                
                // Endpoint delle metriche: richiede autenticazione
                .requestMatchers("/api/v1/metrics").authenticated()
                
                // Tutti gli altri endpoint richiedono autenticazione
                .anyRequest().authenticated()
            )
            
            // 5. Aggiungi il nostro filtro JWT PRIMA del filtro di autenticazione standard
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
}
