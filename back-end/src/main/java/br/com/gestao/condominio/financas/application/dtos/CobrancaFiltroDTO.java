package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;

import java.time.LocalDate;
import java.util.UUID;

/** Filtros da listagem de cobranças (RF45). Todos opcionais. */
public record CobrancaFiltroDTO(
        UUID idUnidade,
        StatusCobranca status,
        StatusInadimplencia statusInadimplencia,
        LocalDate mesReferencia,
        LocalDate dataInicioVencimento
) {}
