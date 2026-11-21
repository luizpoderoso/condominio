package br.com.gestao.condominio.portaria.application.dtos;

import br.com.gestao.condominio.portaria.domain.entities.Visita;

import java.time.Instant;
import java.util.UUID;

public record VisitaResponseDTO(
        UUID id,
        String nomeUnidade,
        String blocoUnidade,
        Instant dataEHoraVisita
) {
    public static VisitaResponseDTO de(Visita visita) {
        return new VisitaResponseDTO(
                visita.getId(),
                visita.getUnidadeDestino().getNome(),
                visita.getUnidadeDestino().getBloco(),
                visita.getDataEHoraVisita()
        );
    }
}
