package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AdicionarPapelDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/papeis")
@RequiredArgsConstructor
public class GerenciarPapelDoUsuarioController {
    private final UsuarioRepository usuarioRepository;
    private  final UsuarioContext usuarioContext;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public void adicionarPapel(@Valid @RequestBody AdicionarPapelDTO requestDto) {
        // Autorização do papel
        switch (usuarioContext.obterUsuarioLogado().papel()) {
            // Porteiro só pode adicionar papel de morador
            case PORTEIRO:
                if (requestDto.papel() != Papel.MORADOR)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Porteiro só pode adicionar papel de Morador.");
                break;

            // Síndico só pode adicionar papel de morador e porteiro
            case SINDICO:
                if (requestDto.papel() == Papel.SINDICO || requestDto.papel() == Papel.ADMINISTRADOR)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Síndico não pode adicionar papel de Administrador ou de Síndico.");
                break;

            // Morador não pode adicionar papel (redundância por segurança)
            case MORADOR:
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Morador não pode adicionar papel.");
        }

        Usuario usuario = usuarioRepository.findById(requestDto.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        usuario.adicionarPapel(requestDto.papel());
    }
}
