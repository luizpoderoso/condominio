package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;

import java.time.Instant;
import java.util.UUID;

public record ChamadoResumoResponseDTO(
        UUID id,
        String titulo,
        UUID unidadeId,
        String nomeUnidade,
        String blocoUnidade,
        Instant dataAbertura,
        StatusChamado status
) {
    public static ChamadoResumoResponseDTO de(Chamado c) {
        return new ChamadoResumoResponseDTO(
                c.getId(),
                c.getTitulo(),
                c.getUnidade().getId(),
                c.getUnidade().getNome(),
                c.getUnidade().getBloco(),
                c.getDataAbertura(),
                c.getStatus());
    }
}
