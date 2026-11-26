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
    public static ChamadoResponseDTO de(Chamado chamado) {
        return new ChamadoResponseDTO(
                chamado.getId(),
                chamado.getTitulo(),
                chamado.getDescricao(),
                chamado.getUnidade().getId(),
                chamado.getUnidade().getNome(),
                chamado.getUnidade().getBloco(),
                chamado.getDataAbertura(),
                chamado.getStatus(),
                chamado.getHistorico().stream().map(HistoricoChamadoResponseDTO::de).toList());
    }
}
