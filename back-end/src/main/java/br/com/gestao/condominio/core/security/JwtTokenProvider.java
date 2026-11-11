package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;

@Component
public class JwtTokenProvider {
    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-minutes}")
    private long jwtExpirationMinutes;

    public String gerarToken(Usuario usuario) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(jwtExpirationMinutes, ChronoUnit.MINUTES);

        // Extrai as roles do usuário para embutir no token
        List<String> papeis = usuario.getPapeis().stream()
                .map(p -> p.getPapel().name())
                .toList();

        return Jwts.builder()
                .subject(usuario.getId().toString())
                .claim("email", usuario.getEmail())
                .claim("papeis", papeis)
                .claim("nomeCompleto", usuario.getNomeCompleto())
                .claim("cpf", usuario.getCpf())
                .claim("dataNascimento", usuario.getDataNascimento().toString()) // Salva no formato YYYY-MM-DD
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .signWith(obterChaveAssinatura())
                .compact();
    }

    public io.jsonwebtoken.Claims obterTodosOsDadosDoToken(String token) {
        return Jwts.parser()
                .verifyWith(obterChaveAssinatura())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private SecretKey obterChaveAssinatura() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }
}