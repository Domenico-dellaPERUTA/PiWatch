// backend/src/main/java/it/quasar_x7/backend/controller/AuthController.java
package it.quasar_x7.backend.controller;

import it.quasar_x7.backend.security.JwtService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final JwtService jwtService;

    // ✅ Leggi le credenziali dalla configurazione (application.yaml -> .env)
    @Value("${app.auth.username}")
    private String validUser;

    @Value("${app.auth.password}")
    private String validPass;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    /**
     * Endpoint pubblico per il login
     * Riceve username e password, restituisce un token JWT se le credenziali sono corrette
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> credentials) {
        String username = credentials.get("username");
        String password = credentials.get("password");

        // Verifica le credenziali
        if (validUser.equals(username) && validPass.equals(password)) {
            // Credenziali corrette: genera il token
            String token = jwtService.generateToken(username);
            
            // Restituisci il token e lo username
            return ResponseEntity.ok(Map.of(
                "token", token,
                "username", username
            ));
        }
        
        // Credenziali errate: restituisci 401 Unauthorized
        return ResponseEntity.status(401).body(Map.of(
            "error", "Credenziali non valide"
        ));
    }
}