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
    public static EncomendaResponseDTO de(Encomenda encomenda) {
        return new EncomendaResponseDTO(
                encomenda.getId(),
                encomenda.getUnidadeDestino().getNome(),
                encomenda.getUnidadeDestino().getBloco(),
                encomenda.getDescricaoAdicional(),
                encomenda.getDataRecebimento(),
                encomenda.getPorte(),
                encomenda.getStatus()
        );
    }
}
