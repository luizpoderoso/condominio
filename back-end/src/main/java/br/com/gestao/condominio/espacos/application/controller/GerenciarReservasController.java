package br.com.gestao.condominio.espacos.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.application.PerfilRequisitante;
import br.com.gestao.condominio.espacos.application.dto.ReservaResponseDTO;
import br.com.gestao.condominio.espacos.domain.entities.Reserva;
import br.com.gestao.condominio.espacos.infrastructure.repository.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.specifications.ReservaSpecifications;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** UC05 — Gerenciar Reservas (listagem e cancelamento). */
@RestController
@RequestMapping("/espacos/reservas")
@RequiredArgsConstructor
public class GerenciarReservasController {

    private static final Sort ORDEM_LISTAGEM =
            Sort.by(Sort.Order.desc("dataReserva"), Sort.Order.desc("turno.horarioInicio"));

    private final ReservaRepository reservaRepo;
    private final UnidadeHabitacionalRepository unidadeRepo;
    private final Clock clock;

    // Listagem de Reservas (RF24): Morador vê apenas as reservas das suas unidades
    @GetMapping
    @Transactional(readOnly = true)
    public List<ReservaResponseDTO> listarReservas(
            @RequestHeader("X-Usuario-Id") UUID idRequisitante, // Simula o usuário logado PROVISORIAMENTE
            @RequestHeader("X-Perfil") PerfilRequisitante perfil, // Simula o perfil da sessão PROVISORIAMENTE
            @RequestParam(required = false) UUID idUnidade,
            @RequestParam(required = false) LocalDate dataInicio,
            @RequestParam(required = false) LocalDate dataFim) {

        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data inicial deve ser anterior ou igual à data final");
        }

        List<Specification<Reserva>> filtros = new ArrayList<>();
        if (perfil.restritoAsProprias()) filtros.add(ReservaSpecifications.deUnidadesDoUsuario(idRequisitante));
        if (idUnidade != null) filtros.add(ReservaSpecifications.daUnidade(idUnidade));
        if (dataInicio != null) filtros.add(ReservaSpecifications.aPartirDe(dataInicio));
        if (dataFim != null) filtros.add(ReservaSpecifications.ate(dataFim));

        return reservaRepo.findAll(Specification.allOf(filtros), ORDEM_LISTAGEM).stream()
                .map(ReservaResponseDTO::de)
                .toList();
    }

    // Solicitação de Cancelamento de Reserva (RF22)
    @PatchMapping("/{idReserva}/cancelar")
    @Transactional
    public ReservaResponseDTO cancelarReserva(
            @PathVariable UUID idReserva,
            @RequestHeader("X-Usuario-Id") UUID idRequisitante, // Simula o usuário logado PROVISORIAMENTE
            @RequestHeader("X-Perfil") PerfilRequisitante perfil) { // Simula o perfil da sessão PROVISORIAMENTE

        Reserva reserva = reservaRepo.findById(idReserva)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva não encontrada."));

        if (perfil.restritoAsProprias()) {
            boolean possuiVinculo = unidadeRepo.existsByIdAndVinculos_Usuario_Id(reserva.getUnidade().getId(), idRequisitante);
            if (!possuiVinculo) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "O Morador não pode cancelar uma reserva de terceiros.");
            }
        }

        if (!reserva.estaAtiva()) {
            throw new RegraDeNegocioException("Esta reserva já está cancelada.");
        }

        boolean prazoValido = reserva.validarPrazoCancelamento(LocalDateTime.now(clock));
        if (!prazoValido) {
            throw new RegraDeNegocioException(
                    "O prazo para cancelamento expirou: as reservas só podem ser canceladas com pelo menos 1 hora de antecedência.");
        }

        reserva.cancelar();
        Reserva reservaAtualizada = reservaRepo.save(reserva);

        return ReservaResponseDTO.de(reservaAtualizada);
    }
}
