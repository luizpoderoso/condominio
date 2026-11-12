package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.enums.Papel;
import io.jsonwebtoken.Claims;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Component
public class UsuarioContext {
    public UsuarioAutenticado obterUsuarioLogado() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated() || "anonymousUser".equals(authentication.getPrincipal())) {
            throw new RuntimeException("Usuário não autenticado");
        }

        Object principal = authentication.getPrincipal();
        UUID id;
        Papel papel;

        if (principal instanceof Claims claims) {
            id = UUID.fromString(claims.getSubject());
            String papelStr = claims.get("papel", String.class);

            if (papelStr == null) {
                throw new RuntimeException("Claim 'papel' ausente no token");
            }

            papel = Papel.valueOf(papelStr);
        } else {
            assert principal != null;
            throw new RuntimeException("Tipo de principal não suportado pelo sistema: " + principal.getClass().getName());
        }

        return new UsuarioAutenticado(id, papel);
    }
}