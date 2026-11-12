package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import jakarta.validation.constraints.AssertTrue;

import java.time.LocalDate;

public record ComunicadoFiltroDTO(
        StatusComunicado status,
        LocalDate de,
        LocalDate ate
) {
    @AssertTrue(message = "A data inicial deve ser anterior à data final")
    public boolean isPeriodoValido() {
        return de == null || ate == null || !de.isAfter(ate);
    }
}
