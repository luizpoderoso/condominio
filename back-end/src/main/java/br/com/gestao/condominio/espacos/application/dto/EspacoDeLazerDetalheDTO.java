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
    public static EspacoDeLazerDetalheDTO de(EspacoDeLazer e) {
        return new EspacoDeLazerDetalheDTO(
                e.getId(),
                e.getNome(),
                e.getCapacidadeMaxima(),
                e.getStatus(),
                e.getTurnosOrdenados().stream()
                        .map(t -> new TurnoDTO(t.getId(), t.getHorarioInicio(), t.getHorarioTermino()))
                        .toList()
        );
    }
}
