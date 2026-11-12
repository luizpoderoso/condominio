package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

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

    public String gerarToken(Usuario usuario, Papel papel) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(jwtExpirationMinutes, ChronoUnit.MINUTES);

        if (usuario.getPapeis().stream().noneMatch(p -> p.getPapel().equals(papel))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Credenciais inválidas");
        }

        return Jwts.builder()
                .subject(usuario.getId().toString())
                .claim("email", usuario.getEmail())
                .claim("papel", papel)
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