package br.com.gestao.condominio.espacos.application.dto;

import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;

import java.util.List;
import java.util.UUID;

/** Listagem e detalhes de um espaço de lazer, com os turnos ordenados por horário. */
public record EspacoDeLazerDetalheDTO(
        UUID id,
        String nome,
        Integer capacidadeMaxima,
        StatusAtividade status,
        List<TurnoDTO> turnos
) {
    public static EspacoDeLazerDetalheDTO de(EspacoDeLazer espaco) {
        return new EspacoDeLazerDetalheDTO(
                espaco.getId(),
                espaco.getNome(),
                espaco.getCapacidadeMaxima(),
                espaco.getStatus(),
                espaco.getTurnosOrdenados().stream()
                        .map(turno -> new TurnoDTO(turno.getId(), turno.getHorarioInicio(), turno.getHorarioTermino()))
                        .toList()
        );
    }
}
