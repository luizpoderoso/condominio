package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.identidade.application.dtos.SenhaRedefinidaDTO;
import br.com.gestao.condominio.identidade.application.services.GeradorDeSenha;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class RedefinirSenhaDoUsuarioController {

    private final UsuarioRepository usuarioRepository;
    private final SessaoRepository sessaoRepository;
    private final PasswordEncoder encoder;
    private final GeradorDeSenha geradorDeSenha;

    @PostMapping("/{id}/redefinir-senha")
    @Transactional
    public ResponseEntity<SenhaRedefinidaDTO> redefinirSenha(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        if (usuario.getStatus() == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível redefinir a senha de um usuário inativo");

        String novaSenha = geradorDeSenha.gerar();
        usuario.setSenha(encoder.encode(novaSenha));

        // Sem isso, a senha antiga continuaria valendo nas sessões já abertas
        sessaoRepository.revogarSessoesAtivasDoUsuario(usuario.getId(), Instant.now());

        usuarioRepository.save(usuario);

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new SenhaRedefinidaDTO(novaSenha));
    }
}
