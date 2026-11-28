package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.financas.application.dtos.DespesaFiltroDTO;
import br.com.gestao.condominio.financas.application.dtos.DespesaRequestDTO;
import br.com.gestao.condominio.financas.application.dtos.DespesaResponseDTO;
import br.com.gestao.condominio.financas.application.specs.DespesaSpecs;
import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.infrastructure.repositories.DespesaRepository;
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

import java.util.UUID;

@RestController
@RequestMapping("/despesas")
@RequiredArgsConstructor
public class ManterDespesasController {

    private final DespesaRepository despesaRepository;

    @GetMapping
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public Page<DespesaResponseDTO> listar(@Valid DespesaFiltroDTO filtro,
                                           Pageable pageable) {
        var ordenacao = Sort.by(
                Sort.Order.desc("mesReferencia"),
                Sort.Order.asc("status"),
                Sort.Order.desc("id"));

        var paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ordenacao);
        return despesaRepository.findAll(DespesaSpecs.comFiltro(filtro), paginacao)
                .map(DespesaResponseDTO::de);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public DespesaResponseDTO consultar(@PathVariable UUID id) {
        return DespesaResponseDTO.de(buscarOuFalhar(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public ResponseEntity<DespesaResponseDTO> criar(@Valid @RequestBody DespesaRequestDTO req) {
        Despesa despesa = Despesa.criar(
                req.valor(),
                req.detalhes(),
                req.mesReferencia());

        despesaRepository.save(despesa);
        return ResponseEntity.status(HttpStatus.CREATED).body(DespesaResponseDTO.de(despesa));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public DespesaResponseDTO atualizar(@PathVariable UUID id,
                                        @Valid @RequestBody DespesaRequestDTO req) {
        Despesa despesa = buscarOuFalhar(id);
        despesa.atualizarDespesa(req.valor(), req.detalhes(), req.mesReferencia());

        despesaRepository.save(despesa);
        return DespesaResponseDTO.de(despesa);
    }

    @PostMapping("/{id}/inativacao")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public DespesaResponseDTO inativar(@PathVariable UUID id) {
        Despesa despesa = buscarOuFalhar(id);
        despesa.inativarDespesa();

        despesaRepository.save(despesa);
        return DespesaResponseDTO.de(despesa);
    }

    private Despesa buscarOuFalhar(UUID idDespesa) {
        return despesaRepository.findById(idDespesa)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Despesa não encontrada"));
    }
}
