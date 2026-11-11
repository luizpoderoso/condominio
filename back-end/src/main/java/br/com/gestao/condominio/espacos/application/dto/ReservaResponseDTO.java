package br.com.gestao.condominio.espacos.application.dto;

import br.com.gestao.condominio.espacos.domain.entities.Reserva;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record ReservaResponseDTO(
        UUID idReserva,
        UUID idEspaco,
        String espacoNome,
        LocalDate dataReserva,
        LocalTime horarioInicio,
        LocalTime horarioTermino,
        UUID idUnidade,
        String unidadeNome,
        String unidadeBloco,
        String status
) {
    public static ReservaResponseDTO de(Reserva reserva) {
        return new ReservaResponseDTO(
                reserva.getId(),
                reserva.getEspaco().getId(),
                reserva.getEspaco().getNome(),
                reserva.getDataReserva(),
                reserva.getTurno().getHorarioInicio(),
                reserva.getTurno().getHorarioTermino(),
                reserva.getUnidade().getId(),
                reserva.getUnidade().getNome(),
                reserva.getUnidade().getBloco(),
                reserva.getStatus().name()
        );
    }
}
