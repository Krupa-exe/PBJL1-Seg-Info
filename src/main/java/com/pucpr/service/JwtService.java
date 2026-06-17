package com.pucpr.service;

import com.pucpr.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.util.Date;

public class JwtService {

    // A SECRET_KEY é carregada via variável de ambiente JWT_SECRET.
    // Se não estiver configurada, lança erro na inicialização.
    private final String SECRET_KEY;

    public JwtService() {
        String envSecret = System.getenv("JWT_SECRET");
        if (envSecret == null || envSecret.length() < 32) {
            throw new IllegalStateException(
                "A variável de ambiente JWT_SECRET não está definida ou tem menos de 32 caracteres. " +
                "Configure-a antes de iniciar o servidor."
            );
        }
        this.SECRET_KEY = envSecret;
    }

    private SecretKey getSigningKey() {
        return Keys.hmacShaKeyFor(SECRET_KEY.getBytes());
    }

    /**
     * Gera um token JWT assinado com HS256.
     * Claims: subject (e-mail), role, iat (emissão), exp (expiração em 15 min).
     */
    public String generateToken(Usuario user) {
        return Jwts.builder()
                .subject(user.getEmail())
                .claim("role", user.getRole())
                .claim("nome", user.getNome())
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 900_000)) // 15 minutos
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * Extrai o e-mail (subject) do token.
     * Lança exceção se o token for inválido ou expirado.
     */
    public String extractEmail(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    /**
     * Valida se o token é autêntico (assinatura correta) e não expirou.
     * Retorna true se válido, false caso contrário.
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (ExpiredJwtException e) {
            System.err.println("Token expirado: " + e.getMessage());
            return false;
        } catch (JwtException e) {
            System.err.println("Token inválido (assinatura ou formato): " + e.getMessage());
            return false;
        } catch (Exception e) {
            System.err.println("Erro inesperado ao validar token: " + e.getMessage());
            return false;
        }
    }
}
