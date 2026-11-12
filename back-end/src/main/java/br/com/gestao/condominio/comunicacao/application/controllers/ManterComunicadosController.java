package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.specs.ComunicadoSpecs;
import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/comunicados")
@RequiredArgsConstructor
public class ManterComunicadosController {

    private final UsuarioContext usuarioContext;
    private final ComunicadoRepository comunicadoRepository;
    private final Clock clock;

    @GetMapping
    @Transactional(readOnly = true)
    public Page<ComunicadoResponseDTO> listar(@Valid ComunicadoFiltroDTO filtro,
                                              Pageable pageable) {
        StatusComunicado status = podeVerInativos()
                ? Optional.ofNullable(filtro.status()).orElse(StatusComunicado.ATIVO)
                : StatusComunicado.ATIVO;

        var filtroEfetivo = new ComunicadoFiltroDTO(status, filtro.de(), filtro.ate());

        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "dataPublicacao").and(Sort.by(Sort.Direction.DESC, "id")));

        return comunicadoRepository
                .findAll(ComunicadoSpecs.comFiltro(filtroEfetivo, clock.getZone()), paginacao)
                .map(ComunicadoResponseDTO::de);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ComunicadoResponseDTO buscar(@PathVariable UUID id) {
        if (!podeVerInativos()) {
            Comunicado comunicado = comunicadoRepository.findByIdAndStatus(id, StatusComunicado.ATIVO)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Comunicado não encontrado"));
            return ComunicadoResponseDTO.de(comunicado);
        }
        Comunicado comunicado = comunicadoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Comunicado não encontrado"));
        return ComunicadoResponseDTO.de(comunicado);
    }

    private boolean podeVerInativos() {
        var papel = usuarioContext.obterUsuarioLogado().papel();
        return papel == Papel.ADMINISTRADOR || papel == Papel.SINDICO;
    }
}
