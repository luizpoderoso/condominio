package br.com.gestao.condominio.financas.application.specs;

import br.com.gestao.condominio.financas.application.dtos.DespesaFiltroDTO;
import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Confere o que a Specification monta, sem banco. */
@SuppressWarnings({"unchecked", "rawtypes"})
class DespesaSpecsTest {

    Root<Despesa> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path<Object> caminhoStatus;
    Path<Object> caminhoMes;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        caminhoStatus = mock(Path.class);
        caminhoMes = mock(Path.class);
        when(root.get("status")).thenReturn(caminhoStatus);
        when(root.get("mesReferencia")).thenReturn(caminhoMes);
    }

    @Test
    void filtroNuloNaoRestringeNada() {
        DespesaSpecs.comFiltro(null).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).conjunction();
        verify(criteriaBuilder, never()).equal(any(), any(Object.class));
    }

    @Test
    void filtroVazioTrazAtivasEInativas() {
        DespesaSpecs.comFiltro(new DespesaFiltroDTO(null, null)).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder, never()).equal(any(), any(Object.class));
        verify(criteriaBuilder, never()).between(any(), any(LocalDate.class), any(LocalDate.class));
    }

    @Test
    void filtraPorStatus() {
        DespesaSpecs.comFiltro(new DespesaFiltroDTO(StatusDespesa.INATIVA, null)).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).equal(caminhoStatus, StatusDespesa.INATIVA);
    }

    @Test
    void filtraPeloMesInteiroDoPrimeiroAoUltimoDia() {
        DespesaSpecs.comFiltro(new DespesaFiltroDTO(null, YearMonth.of(2026, 11))).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).between((Path) caminhoMes, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
    }

    @Test
    void ultimoDiaDoMesRespeitaAnoBissexto() {
        DespesaSpecs.comFiltro(new DespesaFiltroDTO(null, YearMonth.of(2028, 2))).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).between((Path) caminhoMes, LocalDate.of(2028, 2, 1), LocalDate.of(2028, 2, 29));
    }
}
