package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;

import java.util.UUID;

public record PapelUsuarioDTO(UUID id, String papel) {
    public static PapelUsuarioDTO de(PapelUsuario papel) {
        return new PapelUsuarioDTO(papel.getId(), papel.getPapel().toString());
    }
}
