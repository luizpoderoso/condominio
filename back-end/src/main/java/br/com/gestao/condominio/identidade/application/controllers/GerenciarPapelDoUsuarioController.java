package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AdicionarPapelDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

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
        assegurarAutorizacao(requestDto.papel());

        Usuario usuario = usuarioRepository.findById(requestDto.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        usuario.adicionarPapel(requestDto.papel());
    }

    @DeleteMapping("/{idPapel}")
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public void removerPapel(@PathVariable UUID idPapel) {
        Usuario usuario = usuarioRepository.findByPapeisId(idPapel)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        // Redundância
        PapelUsuario papelAlvo = usuario.getPapeis().stream().filter(p -> p.getId().equals(idPapel)).findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Papel não foi encontrado."));

        assegurarAutorizacao(papelAlvo.getPapel());

        // O único Administrador ativo não pode perder o papel de Administrador
        if (papelAlvo.getPapel() == Papel.ADMINISTRADOR) {
            Integer qtdAdminsAtivos = usuarioRepository.countByPapeisPapelAndStatus(Papel.ADMINISTRADOR, StatusUsuario.ATIVO);
            if (qtdAdminsAtivos == 1)
                throw new RegraDeNegocioException("Não é possível desvincular o papel de Administrador do único Administrador ativo no sistema.");
        }
        // O morador não poder ser removido se ainda tiver um vinculo a alguma unidade habitacional
        if (papelAlvo.getPapel() == Papel.MORADOR && !usuario.getVinculos().isEmpty()) {
            throw new RegraDeNegocioException("O usuário possui vínculo com uma unidade habitacional. Remova o vínculo antes de desvincular o papel de Morador.");
        }
        // O morador não poder ser removido se ainda tiver um vinculo a alguma unidade habitacional
        if (papelAlvo.getPapel() == Papel.MORADOR && !usuario.getVinculos().isEmpty()) {
            throw new RegraDeNegocioException("O usuário possui vínculo com uma unidade habitacional. Remova o vínculo antes de desvincular o papel de Morador.");
        }
        usuario.removerPapel(idPapel);
        usuarioRepository.save(usuario);
    }

    private void assegurarAutorizacao(Papel papelAlvo) {
        // Autorização do papel
        switch (usuarioContext.obterUsuarioLogado().papel()) {
            // Porteiro só pode gerenciar papel de morador
            case PORTEIRO:
                if (papelAlvo != Papel.MORADOR)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Porteiro só pode gerenciar papel de Morador.");
                break;

            // Síndico só pode gerenciar papel de morador e porteiro
            case SINDICO:
                if (papelAlvo == Papel.SINDICO || papelAlvo == Papel.ADMINISTRADOR)
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Síndico não pode gerenciar papel de Administrador ou de Síndico.");
                break;

            // Morador não pode gerenciar papel (redundância por segurança)
            case MORADOR:
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Morador não pode gerenciar papel.");
        }
    }
}
