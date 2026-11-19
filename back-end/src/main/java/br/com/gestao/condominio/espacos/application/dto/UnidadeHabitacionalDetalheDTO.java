package br.com.gestao.condominio.espacos.application.dto;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;

import java.util.UUID;

/**
 * Listagem e detalhes de uma unidade habitacional
 */
public record UnidadeHabitacionalDetalheDTO(
        UUID id,
        String nome,
        String bloco,
        StatusAtividade statusAtividade,
        StatusInadimplencia statusInadimplencia
) {
    public static UnidadeHabitacionalDetalheDTO de(UnidadeHabitacional unidade) {
        return new UnidadeHabitacionalDetalheDTO(
                unidade.getId(),
                unidade.getNome(),
                unidade.getBloco(),
                unidade.getStatusAtividade(),
                unidade.getStatusInadimplencia()
        );
    }
}
