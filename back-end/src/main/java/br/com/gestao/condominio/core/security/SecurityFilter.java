package br.com.gestao.condominio.core.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class SecurityFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SecurityFilter.class);

    private final JwtTokenProvider jwtTokenProvider;

    public SecurityFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        var token = recuperarToken(request);

        if (token != null) {
            try {
                var claims = jwtTokenProvider.obterTodosOsDadosDoToken(token);

                // O token de pré-autenticação (login etapa 1) não dá acesso às rotas protegidas
                if (!jwtTokenProvider.ehTokenDeAcesso(claims)) {
                    SecurityContextHolder.clearContext();
                    filterChain.doFilter(request, response);
                    return;
                }

                String papel = claims.get("papel", String.class);

                // Cria a lista de authorities com esse único papel
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + papel));

                var authentication = new UsernamePasswordAuthenticationToken(claims, null, authorities);

                SecurityContextHolder.getContext().setAuthentication(authentication);

            } catch (ExpiredJwtException e) {
                // Caso esperado: a requisição segue sem autenticação e, se a rota for protegida,
                // o AutenticacaoEntryPoint responde 401 dizendo que a sessão expirou
                SecurityContextHolder.clearContext();
                request.setAttribute(AutenticacaoEntryPoint.ATRIBUTO_ERRO_TOKEN, AutenticacaoEntryPoint.TOKEN_EXPIRADO);
            } catch (JwtException | IllegalArgumentException e) {
                // Assinatura inválida, token malformado ou adulterado
                log.debug("Token JWT inválido: {}", e.getMessage());
                SecurityContextHolder.clearContext();
                request.setAttribute(AutenticacaoEntryPoint.ATRIBUTO_ERRO_TOKEN, AutenticacaoEntryPoint.TOKEN_INVALIDO);
            }
        }

        filterChain.doFilter(request, response);
    }

    private String recuperarToken(HttpServletRequest request) {
        var authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return null;
        }
        return authHeader.replace("Bearer ", "");
    }
}