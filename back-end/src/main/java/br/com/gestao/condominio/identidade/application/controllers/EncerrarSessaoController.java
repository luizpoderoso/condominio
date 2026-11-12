package br.com.gestao.condominio.identidade.application.controllers;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import jakarta.transaction.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class EncerrarSessaoController {
    private final SessaoRepository sessaoRepository;
    private final UsuarioContext usuarioContext;

    public EncerrarSessaoController(SessaoRepository sessaoRepository, UsuarioContext usuarioContext) {
        this.sessaoRepository = sessaoRepository;
        this.usuarioContext = usuarioContext;
    }

    @PostMapping("/logout")
    @Transactional
    public void logout() {
        UUID idUsuario = usuarioContext.obterUsuarioLogado().id();
        sessaoRepository.revogarSessoesAtivasDoUsuario(idUsuario, Instant.now());
    }
}
