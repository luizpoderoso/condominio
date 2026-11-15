package br.com.gestao.condominio.portaria.application.dtos;

import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;

import java.time.Instant;
import java.util.UUID;

public record EncomendaResponseDTO(
        UUID id,
        String unidadeDestinoNome,
        String unidadeDestinoBloco,
        String descricaoAdicional,
        Instant dataRecebimento,
        PorteEncomenda porte,
        StatusEncomenda status
) {
    public static EncomendaResponseDTO de(Encomenda e) {
        return new EncomendaResponseDTO(
                e.getId(),
                e.getUnidadeDestino().getNome(),
                e.getUnidadeDestino().getBloco(),
                e.getDescricaoAdicional(),
                e.getDataRecebimento(),
                e.getPorte(),
                e.getStatus()
        );
    }
}
