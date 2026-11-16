package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.espacos.domain.entities.VinculoHabitacional;

import java.util.UUID;

public record VinculoHabitacionalDTO(UUID idUsuario, UUID idUnidade) {
    public static VinculoHabitacionalDTO de(VinculoHabitacional vinculo) {
        return new VinculoHabitacionalDTO(vinculo.getIdUsuario(), vinculo.getIdUnidade());
    }
}
