package br.com.gestao.condominio.portaria.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.portaria.application.dtos.VisitaRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitaResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visita;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitaRepository;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

@RestController
@RequestMapping("/visita")
@RequiredArgsConstructor
public class RegistrarVisitaController {

    private final VisitaRepository visitaRepository;
    private final VisitanteRepository visitanteRepository;
    private final IEspacosIntegrationService iEspacosIntegrationService;
    private final Clock clock;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','ADMINISTRADOR')")
    public ResponseEntity<VisitaResponseDTO> registrar(@Valid @RequestBody VisitaRequestDTO req) {

        Visitante visitante = visitanteRepository.findById(req.idVisitante()).orElseThrow(() -> new RecursoNaoEncontradoException("Visitante não encontrado"));

        if (visitante.getStatus() == StatusVisitante.INATIVO) {
            throw new RegraDeNegocioException("Não é possivel registrar a visita de um visitante inativo");
        }

        UnidadeHabitacional unidadeDestino = iEspacosIntegrationService.buscarUnidadePorId(req.idUnidadeDestino());

        if (unidadeDestino.getStatusAtividade() == StatusAtividade.INATIVO) {
            throw new RegraDeNegocioException("Não é possivel registrar a visita de uma Unidade Habitacional inativa");
        }

        Visita novaVisita = Visita.registrar(visitante, unidadeDestino, clock.instant());
        visitaRepository.save(novaVisita);

        return ResponseEntity.status(HttpStatus.CREATED).body(VisitaResponseDTO.de(novaVisita));
    }

}
