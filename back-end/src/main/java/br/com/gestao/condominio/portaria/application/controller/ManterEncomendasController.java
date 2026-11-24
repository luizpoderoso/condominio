package br.com.gestao.condominio.portaria.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaResponseDTO;
import br.com.gestao.condominio.portaria.application.specs.EncomendaSpecs;
import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import br.com.gestao.condominio.portaria.infrastructure.repositories.EncomendaRepositoy;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/encomendas")
@RequiredArgsConstructor
public class ManterEncomendasController {

    private final EncomendaRepositoy encomendaRepositoy;
    private final IEspacosIntegrationService espacosIntegrationService;
    private final IIdentidadeIntegrationService identidadeIntegrationService;
    private final UsuarioContext usuarioContext;
    private final Clock clock;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
    public ResponseEntity<EncomendaResponseDTO> registrar(@Valid @RequestBody EncomendaRequestDTO req) {

        UnidadeHabitacional unidadeDestino = espacosIntegrationService.buscarUnidadePorId(req.idUnidadeDestino());

        // Unidade inativa não recebe novos registros
        if (!unidadeDestino.estaAtiva())
            throw new RegraDeNegocioException("Não é possível registrar uma encomenda para uma unidade habitacional inativa.");

        Encomenda novaEncomenda = Encomenda.registrar(unidadeDestino, req.descricaoAdicional(), req.porte(), clock.instant());

        encomendaRepositoy.save(novaEncomenda);

        return ResponseEntity.status(HttpStatus.CREATED).body(EncomendaResponseDTO.de(novaEncomenda));
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Page<EncomendaResponseDTO> listar(
            @RequestParam(required = false) Instant de,
            @RequestParam(required = false) Instant ate,
            @RequestParam(required = false) StatusEncomenda status,
            Pageable pageable
    ) {
        if (de != null) {
            if (de.isAfter(clock.instant())) {
                throw new RegraDeNegocioException("Não é possível buscar encomendas com data posterior ao momento atual");
            }

            if (ate != null) {
                if (de.isAfter(ate)) {
                    throw new RegraDeNegocioException("Não é possível buscar encomendas com data inicial posterior ao término do intervalo");
                }
            }

        }

        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "dataRecebimento").and(Sort.by(Sort.Direction.DESC, "unidadeDestino")));

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        Papel papel = usuario.papel();

        Specification<Encomenda> spec = EncomendaSpecs.comData(de, ate, clock.instant()).and(EncomendaSpecs.comStatus(status));

        if (papel == Papel.MORADOR) {
            Set<UUID> idUnidadesDoRequisitante = identidadeIntegrationService.buscarIdsUnidadesDoUsuario(usuario.id());

            spec = spec.and(EncomendaSpecs.dasUnidades(idUnidadesDoRequisitante));
        }
        return encomendaRepositoy.findAll(spec, paginacao).map(EncomendaResponseDTO::de);
    }

    @Transactional
    @PatchMapping("/{id}/atualizar-status")
    @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
    public ResponseEntity<EncomendaResponseDTO> atualizarStatus(@PathVariable UUID id, @RequestBody StatusEncomenda status) {

        Encomenda encomenda = encomendaRepositoy.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Encomenda não encontrada"));

        encomenda.atualizarStatus(status);

        encomendaRepositoy.save(encomenda);

        return ResponseEntity.status(HttpStatus.OK).body(EncomendaResponseDTO.de(encomenda));
    }

}
