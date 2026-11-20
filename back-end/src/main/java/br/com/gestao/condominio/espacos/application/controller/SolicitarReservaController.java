package br.com.gestao.condominio.espacos.application.controller;

import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.application.dto.EspacoDeLazerDTO;
import br.com.gestao.condominio.espacos.application.dto.ReservaResponseDTO;
import br.com.gestao.condominio.espacos.application.dto.SolicitarReservaRequestDTO;
import br.com.gestao.condominio.espacos.application.dto.TurnoDTO;
import br.com.gestao.condominio.espacos.application.dto.UnidadeHabitacionalDTO;
import br.com.gestao.condominio.espacos.domain.entities.*;
import br.com.gestao.condominio.espacos.domain.enums.*;
import br.com.gestao.condominio.espacos.infrastructure.repository.EspacoDeLazerRepository;
import br.com.gestao.condominio.espacos.infrastructure.repository.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/espacos")
@RequiredArgsConstructor
public class SolicitarReservaController {

    private final EspacoDeLazerRepository espacoRepo;
    private final ReservaRepository reservaRepo;
    private final UnidadeHabitacionalRepository unidadeRepo;
    private final UsuarioContext usuarioContext;

    // Carregamento de Espaços
    @GetMapping
    public List<EspacoDeLazerDTO> listarEspacosAtivos() {
        List<EspacoDeLazer> espacos = espacoRepo.findByStatus(StatusAtividade.ATIVO);
        
        return espacos.stream()
                .map(e -> new EspacoDeLazerDTO(e.getId(), e.getNome(), e.getCapacidadeMaxima()))
                .toList();
    }

    // Verificação de Turnos Disponíveis
    @GetMapping("/{idEspaco}/turnos-disponiveis")
    @Transactional(readOnly = true) // mantém a sessão aberta para carregar espaco.getTurnos()
    public List<TurnoDTO> buscarTurnosDisponiveis(
            @PathVariable UUID idEspaco,
            @RequestParam LocalDate data) {
        
        EspacoDeLazer espaco = espacoRepo.findById(idEspaco)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espaço não encontrado"));

        List<Reserva> reservasDaData = reservaRepo.findByEspacoIdAndDataReservaAndStatus(idEspaco, data, StatusReserva.ATIVA);
        List<UUID> turnosOcupadosIds = reservasDaData.stream()
                .map(reserva -> reserva.getTurno().getId())
                .toList();

        // Filtragem de turnos disponíveis
        return espaco.getTurnos().stream()
                .filter(turno -> !turnosOcupadosIds.contains(turno.getId()))
                .map(turno -> new TurnoDTO(turno.getId(), turno.getHorarioInicio(), turno.getHorarioTermino()))
                .toList();
    }

    // Unidades habitacionais ativas do morador logado, para a escolha da unidade da reserva
    @GetMapping("/unidades-vinculadas")
    @PreAuthorize("hasRole('MORADOR')")
    public List<UnidadeHabitacionalDTO> listarUnidadesVinculadas() {
        UUID idRequisitante = usuarioContext.obterUsuarioLogado().id();
        return unidadeRepo.findByVinculos_Usuario_IdAndStatusAtividadeOrderByBlocoAscNomeAsc(idRequisitante, StatusAtividade.ATIVO)
                .stream()
                .map(unidade -> new UnidadeHabitacionalDTO(unidade.getId(), unidade.getNome(), unidade.getBloco()))
                .toList();
    }

    // Efetivação da Reserva (somente Morador)
    @PostMapping("/{idEspaco}/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('MORADOR')")
    @Transactional
    public ReservaResponseDTO solicitarReserva(
            @PathVariable UUID idEspaco,
            @RequestBody @Valid SolicitarReservaRequestDTO dto) {

        UUID idRequisitante = usuarioContext.obterUsuarioLogado().id();

        EspacoDeLazer espaco = espacoRepo.findByIdAndStatus(idEspaco, StatusAtividade.ATIVO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Espaço indisponível ou inativo"));

        boolean isMoradorVinculado = unidadeRepo.existsByIdAndVinculos_Usuario_Id(dto.idUnidade(), idRequisitante);
        if (!isMoradorVinculado) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não possui vínculo com esta unidade");
        }

        UnidadeHabitacional unidade = unidadeRepo.findById(dto.idUnidade())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unidade não encontrada"));

        // Fluxo alternativo: é necessário possuir vínculo com uma unidade habitacional ativa
        if (!unidade.estaAtiva()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "É necessário possuir vínculo com uma unidade habitacional ativa. Procure a administração.");
        }

        if (unidade.getStatusInadimplencia() == StatusInadimplencia.INADIMPLENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unidade com pendências financeiras");
        }

        boolean statusOcupacao = reservaRepo.existsByEspacoIdAndDataReservaAndTurnoIdAndStatus(
                idEspaco, dto.data(), dto.idTurno(), StatusReserva.ATIVA);
        if (statusOcupacao) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O turno selecionado já está ocupado");
        }

        Turno turno = espaco.getTurnos().stream()
                .filter(candidato -> candidato.getId().equals(dto.idTurno()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Turno inválido para este espaço"));

        Reserva novaReserva = new Reserva();
        novaReserva.setEspaco(espaco);
        novaReserva.setTurno(turno);
        novaReserva.setUnidade(unidade);
        novaReserva.setDataReserva(dto.data());
        novaReserva.setStatus(StatusReserva.ATIVA);

        Reserva reservaSalva = reservaRepo.save(novaReserva);

        return ReservaResponseDTO.de(reservaSalva);
    }
}