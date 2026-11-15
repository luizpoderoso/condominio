package br.com.gestao.condominio.portaria.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.portaria.application.dtos.VisitaResponseDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.application.specs.VisitanteSpecs;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitaRepository;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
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

import java.util.UUID;

@RestController
@RequestMapping("/visitantes")
@RequiredArgsConstructor
public class ManterVisitantesController {

  private final VisitanteRepository visitanteRepository;
  private final VisitaRepository visitaRepository;

  @GetMapping
  @Transactional(readOnly = true)
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public Page<VisitanteResponseDTO> listar(@RequestParam(required = false) String nome, Pageable pageable) {

    Specification<Visitante> spec = Specification.where(VisitanteSpecs.comNome(nome))
        .and(VisitanteSpecs.apenasAtivos());

    Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
        Sort.by(Sort.Direction.DESC, "nome"));

    return visitanteRepository.findAll(spec, paginacao).map(VisitanteResponseDTO::de);
  }

  @PostMapping
  @Transactional
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public ResponseEntity<VisitanteResponseDTO> registrar(@Valid @RequestBody VisitanteRequestDTO req) {

    Visitante novoVisitante = Visitante.registrar(req.nome(), req.cpf());

    visitanteRepository.save(novoVisitante);

    return ResponseEntity.status(HttpStatus.CREATED).body(VisitanteResponseDTO.de(novoVisitante));
  }

  @PatchMapping("/{id}/inativar")
  @Transactional
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public ResponseEntity<VisitanteResponseDTO> inativar(@PathVariable UUID id) {

    Visitante visitante = visitanteRepository.findById(id)
        .orElseThrow(() -> new RecursoNaoEncontradoException("Visitante não encontrado"));

    visitante.inativar();

    visitanteRepository.save(visitante);

    return ResponseEntity.status(HttpStatus.OK).body(VisitanteResponseDTO.de(visitante));
  }

  @GetMapping("/{id}/visita")
  @Transactional(readOnly = true)
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public Page<VisitaResponseDTO> listarVisitas (@PathVariable UUID id, Pageable pageable) {

    boolean existeVisitante = visitanteRepository.existsById(id);
    if (!existeVisitante) {
      throw new RecursoNaoEncontradoException("Visitante não encontrado");
    }

    Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "dataEHoraVisita").and(Sort.by(Sort.Direction.DESC, "id")));

    return visitaRepository.findAllByVisitanteId(id, paginacao).map(VisitaResponseDTO::de);
  }
}
