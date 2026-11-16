package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/* DTO para saída de dados da classe Usuario como resposta de requisições */
public record UsuarioResponseDTO (
        UUID id,
        String nomeCompleto,
        String cpf,
        String email,
        LocalDate dataNascimento,
        StatusUsuario status,
        List<Papel> papeis
) {
    public static UsuarioResponseDTO de(Usuario usuario){
        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNomeCompleto(),
                usuario.getCpf(),
                usuario.getEmail(),
                usuario.getDataNascimento(),
                usuario.getStatus(),
                usuario.getPapeis().stream().map(PapelUsuario::getPapel).toList()
        );
    }
}
