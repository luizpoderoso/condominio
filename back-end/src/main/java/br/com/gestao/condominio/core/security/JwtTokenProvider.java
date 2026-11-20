package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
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
import java.util.UUID;

@Component
public class JwtTokenProvider {
    /** Claim que diferencia o token de acesso do token de pré-autenticação. */
    public static final String CLAIM_TIPO = "tipo";
    public static final String TIPO_ACESSO = "ACESSO";
    public static final String TIPO_PRE_AUTH = "PRE_AUTH";

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.jwt.expiration-minutes}")
    private long jwtExpirationMinutes;

    @Value("${app.jwt.pre-auth-expiration-minutes:5}")
    private long preAuthExpirationMinutes;

    /** Token de acesso: só é emitido depois que o usuário escolhe um dos seus papéis. */
    public String gerarToken(Usuario usuario, Papel papel) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(jwtExpirationMinutes, ChronoUnit.MINUTES);

        if (usuario.getPapeis().stream().noneMatch(papelUsuario -> papelUsuario.getPapel().equals(papel))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Credenciais inválidas");
        }

        return Jwts.builder()
                .subject(usuario.getId().toString())
                .claim(CLAIM_TIPO, TIPO_ACESSO)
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

    /**
     * Token de pré-autenticação: prova que o e-mail e a senha já foram validados.
     * Não carrega papel e não dá acesso a nenhuma rota protegida; serve apenas
     * para trocar pelo token de acesso em /auth/selecionar-papel.
     */
    public String gerarPreAuthToken(Usuario usuario) {
        Instant agora = Instant.now();
        Instant expiracao = agora.plus(preAuthExpirationMinutes, ChronoUnit.MINUTES);

        return Jwts.builder()
                .subject(usuario.getId().toString())
                .claim(CLAIM_TIPO, TIPO_PRE_AUTH)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiracao))
                .signWith(obterChaveAssinatura())
                .compact();
    }

    /** Valida o token de pré-autenticação e devolve o id do usuário. Responde 401 se for inválido ou expirado. */
    public UUID validarPreAuthToken(String token) {
        try {
            Claims claims = obterTodosOsDadosDoToken(token);
            if (!TIPO_PRE_AUTH.equals(claims.get(CLAIM_TIPO, String.class))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pré-autenticação inválida ou expirada");
            }
            return UUID.fromString(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pré-autenticação inválida ou expirada");
        }
    }

    public boolean ehTokenDeAcesso(Claims claims) {
        return TIPO_ACESSO.equals(claims.get(CLAIM_TIPO, String.class));
    }

    public Claims obterTodosOsDadosDoToken(String token) {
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
