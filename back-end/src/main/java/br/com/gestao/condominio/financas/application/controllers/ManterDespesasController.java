package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.financas.application.dtos.DespesaFiltroDTO;
import br.com.gestao.condominio.financas.application.dtos.DespesaResponseDTO;
import br.com.gestao.condominio.financas.application.specs.DespesaSpecs;
import br.com.gestao.condominio.financas.infrastructure.repositories.DespesaRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
