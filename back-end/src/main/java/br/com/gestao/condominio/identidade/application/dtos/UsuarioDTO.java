package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.time.LocalDate;
import java.util.UUID;

public record UsuarioDTO(UUID id, String nomeCompleto, String email, String cpf, LocalDate dataNascimento) {
    public static UsuarioDTO de(Usuario usuario) {
        return new UsuarioDTO(
                usuario.getId(),
                usuario.getNomeCompleto(),
                usuario.getEmail(),
                usuario.getCpf(),
                usuario.getDataNascimento()
        );
    }
}
