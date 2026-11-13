package br.com.gestao.condominio.comunicacao.application.dtos;

import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

public record ChamadoFiltroDTO(
        String titulo,
        LocalDate de,
        LocalDate ate
) {
    @AssertTrue(message = "A data inicial deve ser anterior à data final")
    public boolean isPeriodoValido() {
        return de == null || ate == null || !de.isAfter(ate);
    }
}
