package br.com.gestao.condominio.portaria.application.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.gestao.condominio.portaria.application.dtos.VisitanteRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/visitantes")
@RequiredArgsConstructor
public class ManterVisitantesController {

  private final VisitanteRepository visitanteRepository;

  @PostMapping
  @Transactional
  @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
  public ResponseEntity<VisitanteResponseDTO> registrar(@Valid @RequestBody VisitanteRequestDTO req) {

    Visitante novoVisitante = Visitante.registrar(req.nome(), req.cpf());

    visitanteRepository.save(novoVisitante);

    return ResponseEntity.status(HttpStatus.CREATED).body(VisitanteResponseDTO.de(novoVisitante));
  }

}
