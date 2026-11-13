package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ChamadoResponseDTO(
        UUID id,
        String titulo,
        String descricao,
        UUID unidadeId,
        String nomeUnidade,
        String blocoUnidade,
        Instant dataAbertura,
        StatusChamado status,
        List<HistoricoChamadoResponseDTO> historico
) {
    public static ChamadoResponseDTO de(Chamado c) {
        return new ChamadoResponseDTO(
                c.getId(),
                c.getTitulo(),
                c.getDescricao(),
                c.getUnidade().getId(),
                c.getUnidade().getNome(),
                c.getUnidade().getBloco(),
                c.getDataAbertura(),
                c.getStatus(),
                c.getHistorico().stream().map(HistoricoChamadoResponseDTO::de).toList());
    }
}
