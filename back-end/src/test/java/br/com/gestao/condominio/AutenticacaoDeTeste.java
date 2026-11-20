package br.com.gestao.condominio;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

/**
 * Gera tokens JWT assinados com a mesma chave da aplicação, para os testes passarem
 * pelo SecurityFilter de verdade (como o front faz depois do login).
 * Uso: mockMvc.perform(get(...).with(autenticacao.como(idUsuario, "MORADOR")))
 */
@TestComponent
public class AutenticacaoDeTeste {

    @Value("${app.jwt.secret}")
    private String segredo;

    /** Requisição autenticada como o usuário e o papel informados. */
    public RequestPostProcessor como(UUID idUsuario, String papel) {
        return comToken(tokenDeAcesso(idUsuario, papel, Instant.now().plus(10, ChronoUnit.MINUTES)));
    }

    /** Requisição com um token de acesso bem assinado, mas que expirou há um minuto. */
    public RequestPostProcessor comTokenExpirado(UUID idUsuario, String papel) {
        return comToken(tokenDeAcesso(idUsuario, papel, Instant.now().minus(1, ChronoUnit.MINUTES)));
    }

    private String tokenDeAcesso(UUID idUsuario, String papel, Instant expiracao) {
        return Jwts.builder()
                .subject(idUsuario.toString())
                .claim("tipo", "ACESSO")
                .claim("papel", papel)
                .issuedAt(Date.from(expiracao.minus(10, ChronoUnit.MINUTES)))
                .expiration(Date.from(expiracao))
                .signWith(Keys.hmacShaKeyFor(segredo.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    /** Requisição com um valor qualquer no header Authorization (ex.: token inválido). */
    public RequestPostProcessor comToken(String token) {
        return requisicao -> {
            requisicao.addHeader("Authorization", "Bearer " + token);
            return requisicao;
        };
    }
}
