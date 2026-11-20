package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.entities.HistoricoDeChamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;

import java.time.Instant;

public record HistoricoChamadoResponseDTO(
        StatusChamado statusRegistrado,
        Instant dataAlteracao
) {
    public static HistoricoChamadoResponseDTO de(HistoricoDeChamado historico) {
        return new HistoricoChamadoResponseDTO(
                historico.getStatusRegistrado(),
                historico.getDataAlteracao()
        );
    }
}
