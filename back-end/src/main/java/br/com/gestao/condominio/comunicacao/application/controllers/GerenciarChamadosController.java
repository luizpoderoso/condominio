package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResponseDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResumoResponseDTO;
import br.com.gestao.condominio.comunicacao.application.specs.ChamadoSpecs;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/chamados")
@RequiredArgsConstructor
public class GerenciarChamadosController {

    private final UsuarioContext usuarioContext;
    private final IIdentidadeIntegrationService identidadeService;
    private final ChamadoRepository chamadoRepository;
    private final Clock clock;

    @GetMapping
    @Transactional(readOnly = true)
    public Page<ChamadoResumoResponseDTO> listar(@Valid ChamadoFiltroDTO filtro,
                                                 Pageable pageable) {
        Set<UUID> unidades = unidadesPermitidas();

        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());

        return chamadoRepository
                .findAll(ChamadoSpecs.comFiltro(filtro, clock.getZone(), unidades), paginacao)
                .map(ChamadoResumoResponseDTO::de);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public ChamadoResponseDTO buscar(@PathVariable UUID id) {
        Set<UUID> unidades = unidadesPermitidas();

        Optional<Chamado> chamado = (unidades == null)
                ? chamadoRepository.findDetalheById(id)
                : chamadoRepository.findDetalheByIdAndUnidadeIdIn(id, unidades);

        return chamado
                .map(ChamadoResponseDTO::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Chamado não encontrado"));
    }

    private Set<UUID> unidadesPermitidas() {
        var usuario = usuarioContext.obterUsuarioLogado();
        var papel = usuario.papel();
        boolean equipe = papel == Papel.ADMINISTRADOR || papel == Papel.SINDICO || papel == Papel.PORTEIRO;

        if (equipe) return null;

        return identidadeService.buscarIdsUnidadesDoUsuario(usuario.id());
    }
}
