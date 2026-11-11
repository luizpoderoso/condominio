package br.com.gestao.condominio.espacos.application;

import br.com.gestao.condominio.espacos.application.dto.EspacoDeLazerDTO;
import br.com.gestao.condominio.espacos.application.dto.ReservaResponseDTO;
import br.com.gestao.condominio.espacos.application.dto.SolicitarReservaRequestDTO;
import br.com.gestao.condominio.espacos.application.dto.TurnoDTO;
import br.com.gestao.condominio.espacos.domain.*;
import br.com.gestao.condominio.espacos.infrastructure.EspacoDeLazerRepository;
import br.com.gestao.condominio.espacos.infrastructure.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.UnidadeHabitacionalRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/espacos")
@RequiredArgsConstructor
public class SolicitarReservaController {

    private final EspacoDeLazerRepository espacoRepo;
    private final ReservaRepository reservaRepo;
    private final UnidadeHabitacionalRepository unidadeRepo;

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
                .map(r -> r.getTurno().getId())
                .toList();

        // Filtragem de turnos disponíveis
        return espaco.getTurnos().stream()
                .filter(turno -> !turnosOcupadosIds.contains(turno.getId()))
                .map(t -> new TurnoDTO(t.getId(), t.getHorarioInicio(), t.getHorarioTermino()))
                .toList();
    }

    // Efetivação da Reserva
    @PostMapping("/{idEspaco}/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ReservaResponseDTO solicitarReserva(
            @PathVariable UUID idEspaco,
            @RequestHeader("X-Usuario-Id") UUID idRequisitante, // Simula o usuário logado PROVISORIAMENTE
            @RequestBody @Valid SolicitarReservaRequestDTO dto) {

        EspacoDeLazer espaco = espacoRepo.findByIdAndStatus(idEspaco, StatusAtividade.ATIVO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Espaço indisponível ou inativo"));

        boolean isMoradorVinculado = unidadeRepo.existsByIdAndVinculos_Usuario_Id(dto.idUnidade(), idRequisitante);
        if (!isMoradorVinculado) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não possui vínculo com esta unidade");
        }

        UnidadeHabitacional unidade = unidadeRepo.findById(dto.idUnidade())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unidade não encontrada"));

        if (unidade.getStatusInadimplencia() == StatusInadimplencia.INADIMPLENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unidade com pendências financeiras");
        }

        boolean statusOcupacao = reservaRepo.existsByEspacoIdAndDataReservaAndTurnoIdAndStatus(
                idEspaco, dto.data(), dto.idTurno(), StatusReserva.ATIVA);
        if (statusOcupacao) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O turno selecionado já está ocupado");
        }

        Turno turno = espaco.getTurnos().stream()
                .filter(t -> t.getId().equals(dto.idTurno()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Turno inválido para este espaço"));

        Reserva novaReserva = new Reserva();
        novaReserva.setEspaco(espaco);
        novaReserva.setTurno(turno);
        novaReserva.setUnidade(unidade);
        novaReserva.setDataReserva(dto.data());
        novaReserva.setStatus(StatusReserva.ATIVA);

        Reserva reservaSalva = reservaRepo.save(novaReserva);

        return new ReservaResponseDTO(
                reservaSalva.getId(),
                espaco.getNome(),
                reservaSalva.getDataReserva(),
                reservaSalva.getStatus().name()
        );
    }
}