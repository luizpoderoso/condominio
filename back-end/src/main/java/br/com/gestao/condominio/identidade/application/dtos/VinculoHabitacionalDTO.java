package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;

import java.util.UUID;

public record VinculoHabitacionalDTO(UUID id, UUID idUsuario, UUID idUnidade) {
    public static VinculoHabitacionalDTO de(VinculoHabitacional vinculo) {
        return new VinculoHabitacionalDTO(vinculo.getId(), vinculo.getIdUsuario(), vinculo.getIdUnidade());
    }
}
