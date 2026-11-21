package br.com.gestao.condominio.espacos.application.controller;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.application.dto.ReservaResponseDTO;
import br.com.gestao.condominio.espacos.domain.entities.Reserva;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.espacos.infrastructure.repository.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.specifications.ReservaSpecifications;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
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

/** Gerenciar Reservas (listagem e cancelamento). */
@RestController
@RequestMapping("/espacos/reservas")
@RequiredArgsConstructor
public class GerenciarReservasController {

    // O id desempata registros com os mesmos valores (ex.: usuários inativos anonimizados), deixando a paginação estável
    private static final Sort ORDEM_LISTAGEM =
            Sort.by(Sort.Order.desc("dataReserva"), Sort.Order.desc("turno.horarioInicio"), Sort.Order.desc("id"));

    private final ReservaRepository reservaRepo;
    private final UnidadeHabitacionalRepository unidadeRepo;
    private final Clock clock;
    private final UsuarioContext usuarioContext;

    // Listagem de Reservas: Morador vê apenas as reservas das suas unidades
    @GetMapping
    @Transactional(readOnly = true)
    public Page<ReservaResponseDTO> listarReservas(
            @RequestParam(required = false) UUID idUnidade,
            @RequestParam(required = false) LocalDate dataInicio,
            @RequestParam(required = false) LocalDate dataFim,
            Pageable pageable) {

        if (dataInicio != null && dataFim != null && dataInicio.isAfter(dataFim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data inicial deve ser anterior ou igual à data final");
        }

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        List<Specification<Reserva>> filtros = new ArrayList<>();
        if (usuario.papel() == Papel.MORADOR) filtros.add(ReservaSpecifications.deUnidadesDoUsuario(usuario.id()));
        if (idUnidade != null) filtros.add(ReservaSpecifications.daUnidade(idUnidade));
        if (dataInicio != null) filtros.add(ReservaSpecifications.aPartirDe(dataInicio));
        if (dataFim != null) filtros.add(ReservaSpecifications.ate(dataFim));

        // A ordenação é fixa: a enviada pelo cliente é ignorada
        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);
        return reservaRepo.findAll(Specification.allOf(filtros), paginacao).map(ReservaResponseDTO::de);
    }

    // Solicitação de Cancelamento de Reserva
    @PatchMapping("/{idReserva}/cancelar")
    @Transactional
    public ReservaResponseDTO cancelarReserva(
            @PathVariable UUID idReserva) {

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        Reserva reserva = reservaRepo.findById(idReserva)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Reserva não encontrada."));

        // Morador só cancela reservas das próprias unidades; Porteiro, Síndico e Administrador cancelam qualquer uma
        if (usuario.papel() == Papel.MORADOR) {
            boolean possuiVinculo = unidadeRepo.existsByIdAndVinculos_Usuario_Id(reserva.getUnidade().getId(), usuario.id());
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
