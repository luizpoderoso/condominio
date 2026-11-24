package br.com.gestao.condominio.portaria.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.portaria.application.dtos.VisitaResponseDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.application.specs.VisitanteSpecs;
import br.com.gestao.condominio.portaria.domain.entities.Visita;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/visitantes")
@RequiredArgsConstructor
public class ManterVisitantesController {

  // Ordem alfabética; o id desempata nomes iguais (ex.: visitantes anonimizados), deixando a paginação estável
  private static final Sort ORDEM_LISTAGEM = Sort.by("nome", "id");

  private final VisitanteRepository visitanteRepository;

  @GetMapping
  @Transactional(readOnly = true)
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public Page<VisitanteResponseDTO> listar(@RequestParam(required = false) String nome, Pageable pageable) {

    Specification<Visitante> spec = Specification.where(VisitanteSpecs.comNome(nome))
        .and(VisitanteSpecs.apenasAtivos());

    // A ordenação é fixa: a enviada pelo cliente é ignorada
    Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);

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

  @GetMapping(value = {"/{id}/visita", "/{id}/visitas"})
  @Transactional(readOnly = true)
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public Page<VisitaResponseDTO> listarVisitas(@PathVariable UUID id, Pageable pageable) {

    Visitante visitante = visitanteRepository.findById(id)
        .orElseThrow(() -> new RecursoNaoEncontradoException("Visitante não encontrado"));

    List<Visita> todasVisitas = visitante.getVisitas();

    List<Visita> ordenadas = todasVisitas.stream()
        .sorted(Comparator.comparing(Visita::getDataEHoraVisita, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Visita::getId, Comparator.nullsLast(Comparator.reverseOrder())))
        .toList();

    Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());

    int inicio = (int) paginacao.getOffset();
    int fim = Math.min(inicio + paginacao.getPageSize(), ordenadas.size());

    List<VisitaResponseDTO> conteudo = inicio >= ordenadas.size()
        ? List.of()
        : ordenadas.subList(inicio, fim).stream().map(VisitaResponseDTO::de).toList();

    return new PageImpl<>(conteudo, paginacao, ordenadas.size());
  }
}
