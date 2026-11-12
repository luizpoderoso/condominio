package br.com.gestao.condominio.core.security;

import io.jsonwebtoken.Claims;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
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

        if (principal instanceof Claims claims) {
            id = UUID.fromString(claims.getSubject());
        } else if (principal instanceof String principalString) {
            id = UUID.fromString(principalString);

        } else {
            throw new RuntimeException("Tipo de principal não suportado pelo sistema: " + principal.getClass().getName());
        }

        List<String> papeis = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority().replace("ROLE_", ""))
                .toList();

        return new UsuarioAutenticado(id, papeis);
    }
}