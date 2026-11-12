package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoRequestDTO;
import br.com.gestao.condominio.comunicacao.application.specs.ComunicadoSpecs;
import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
    private final IIdentidadeIntegrationService identidadeService;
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

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public ResponseEntity<ComunicadoResponseDTO> criar(@Valid @RequestBody ComunicadoRequestDTO req) {

        Usuario emissor = identidadeService.buscarUsuarioPorId(usuarioContext.obterUsuarioLogado().id());
        Comunicado comunicado = Comunicado.publicar(emissor, req.titulo().trim(), req.conteudo().trim(), clock.instant());

        comunicadoRepository.save(comunicado);
        return ResponseEntity.status(HttpStatus.CREATED).body(ComunicadoResponseDTO.de(comunicado));
    }

    @PostMapping("/{id}/inativacao")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public ComunicadoResponseDTO inativar(@PathVariable UUID id) {
        Comunicado comunicado = comunicadoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Comunicado não encontrado"));

        comunicado.inativar();
        comunicadoRepository.save(comunicado);
        return ComunicadoResponseDTO.de(comunicado);
    }

    private boolean podeVerInativos() {
        var papel = usuarioContext.obterUsuarioLogado().papel();
        return papel == Papel.ADMINISTRADOR || papel == Papel.SINDICO;
    }
}
