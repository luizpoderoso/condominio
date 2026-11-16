package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.identidade.application.dtos.AdicionarVinculoHabitacionalDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/vinculos")
@RequiredArgsConstructor
public class GerenciarVinculosAUnidadeController {
    private final UsuarioRepository usuarioRepository;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO', 'SINDICO', 'ADMINISTRADOR')")
    public void adicionarVinculo(@RequestBody @Valid AdicionarVinculoHabitacionalDTO requestDTO) {
        Usuario usuario = usuarioRepository.findById(requestDTO.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        usuario.adicionarVinculo(requestDTO.idUnidade());
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO', 'SINDICO', 'ADMINISTRADOR')")
    public void removerVinculo(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findByVinculosId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        usuario.removerVinculo(id);
        usuarioRepository.save(usuario);
    }
}
