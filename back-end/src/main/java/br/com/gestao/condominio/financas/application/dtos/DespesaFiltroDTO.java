package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.YearMonth;

public record DespesaFiltroDTO(
        StatusDespesa status,

        @DateTimeFormat(pattern = "yyyy-MM")
        YearMonth mes
) {}
