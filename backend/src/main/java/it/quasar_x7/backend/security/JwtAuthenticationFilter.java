// backend/src/main/java/it/quasar_x7/backend/security/JwtAuthenticationFilter.java
package it.quasar_x7.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component // dice a Spring di creare un'istanza di questo filtro e gestirla come Bean.
public class JwtAuthenticationFilter extends OncePerRequestFilter { //Assicura che il filtro venga eseguito una sola volta per ogni richiesta

    private final JwtService jwtService;

    // Iniezione delle dipendenze tramite costruttore (best practice)
    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                    HttpServletResponse response, 
                                    FilterChain filterChain) throws ServletException, IOException {
        
        // 1. Prendi l'header "Authorization" dalla richiesta
        final String authHeader = request.getHeader("Authorization");

        // 2. Se non c'è o non inizia con "Bearer ", passa la richiesta al filtro successivo
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        // 3. Estrai il token (rimuovendo il prefisso "Bearer ")
        final String jwt = authHeader.substring(7);
        
        // 4. Verifica se il token è valido
        if (jwtService.isTokenValid(jwt)) {
            // 5. Estrai lo username dal token
            String username = jwtService.extractUsername(jwt);
            
            // 6. Crea un oggetto di autenticazione per Spring Security
            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                    username, 
                    null, // Le credenziali (password) non servono più, il token è la prova
                    Collections.emptyList() // Autorità/ruoli (per ora vuoti, possiamo aggiungerli dopo)
            );
            
            // 7. Aggiungi i dettagli della richiesta web
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            
            // 8. Imposta l'autenticazione nel contesto di sicurezza di Spring
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        // 9. Continua la catena di filtri (verso il Controller)
        filterChain.doFilter(request, response);
    }
}