package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;

import java.time.Instant;
import java.util.UUID;

public record ComunicadoResponseDTO(
        UUID id,
        String titulo,
        String conteudo,
        Instant dataPublicacao,
        StatusComunicado status,
        String nomeEmissor
) {
    public static ComunicadoResponseDTO de(Comunicado c) {
        return new ComunicadoResponseDTO(
                c.getId(),
                c.getTitulo(),
                c.getConteudo(),
                c.getDataPublicacao(),
                c.getStatus(),
                c.getEmissor().getNomeCompleto()
        );
    }
}
