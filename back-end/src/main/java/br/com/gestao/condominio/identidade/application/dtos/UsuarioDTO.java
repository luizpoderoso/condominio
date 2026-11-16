package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record UsuarioDTO(UUID id,
                         String status,
                         String nomeCompleto,
                         String email,
                         String cpf,
                         LocalDate dataNascimento,
                         Optional<List<PapelUsuarioDTO>> papeis,
                         Optional<List<VinculoHabitacionalDTO>> vinculos
) {
    public static UsuarioDTO de(Usuario usuario) {
        return new UsuarioDTO(
                usuario.getId(),
                usuario.getStatus().toString(),
                usuario.getNomeCompleto(),
                usuario.getEmail(),
                usuario.getCpf(),
                usuario.getDataNascimento(),
                Optional.empty(),
                Optional.empty()
        );
    }

    public static UsuarioDTO de(Usuario usuario, List<PapelUsuario> papeis, List<VinculoHabitacional> vinculos) {
        return new UsuarioDTO(
                usuario.getId(),
                usuario.getStatus().toString(),
                usuario.getNomeCompleto(),
                usuario.getEmail(),
                usuario.getCpf(),
                usuario.getDataNascimento(),
                Optional.of(papeis.stream().map(PapelUsuarioDTO::de).toList()),
                Optional.of(vinculos.stream().map(VinculoHabitacionalDTO::de).toList())
        );
    }
}
