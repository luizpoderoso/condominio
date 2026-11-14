package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Filtros da listagem de cobranças (RF45). Todos opcionais. */
public record CobrancaFiltroDTO(
        UUID idUnidade,
        StatusCobranca status,
        StatusInadimplencia statusInadimplencia,
        @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia,
        LocalDate dataInicioVencimento
) {}
