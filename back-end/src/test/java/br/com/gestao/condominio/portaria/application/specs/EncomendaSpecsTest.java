package br.com.gestao.condominio.portaria.application.specs;

import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Manter encomendas: listagem de encomendas
 * Verifica que os parâmetros viram predicados (sem banco).
 */
@SuppressWarnings({"unchecked", "rawtypes"})
class EncomendaSpecsTest {

    private static final Instant AGORA = Instant.parse("2026-11-12T15:00:00Z");
    private static final Instant DE = Instant.parse("2026-11-01T03:00:00Z");
    private static final Instant ATE = Instant.parse("2026-11-10T03:00:00Z");

    Root<Encomenda> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path<Instant> caminhoData;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        caminhoData = mock(Path.class);
        when(root.<Instant>get("dataRecebimento")).thenReturn(caminhoData);
    }

    // ---------- comData ----------

    @Test
    void dataInicialEInclusiva() {
        EncomendaSpecs.comData(DE, ATE, AGORA).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).greaterThanOrEqualTo(caminhoData, DE);
    }

    @Test
    void semDataInicialNaoLimitaOComeco() {
        EncomendaSpecs.comData(null, ATE, AGORA).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder, never()).greaterThanOrEqualTo(eq(caminhoData), any(Instant.class));
    }

    @Test
    void dataFinalEInclusiva() {
        EncomendaSpecs.comData(DE, ATE, AGORA).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).lessThanOrEqualTo(caminhoData, ATE);
        verify(criteriaBuilder, never()).lessThanOrEqualTo(caminhoData, AGORA);
    }

    @Test
    void semDataFinalOLimiteEOInstanteAtual() {
        EncomendaSpecs.comData(DE, null, AGORA).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).lessThanOrEqualTo(caminhoData, AGORA);
    }

    @Test
    void semPeriodoSoExcluiEncomendasDoFuturo() {
        EncomendaSpecs.comData(null, null, AGORA).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder, never()).greaterThanOrEqualTo(eq(caminhoData), any(Instant.class));
        verify(criteriaBuilder).lessThanOrEqualTo(caminhoData, AGORA);
    }

    @Test
    void combinaOsPredicadosComE() {
        Predicate depois = mock(Predicate.class);
        Predicate antes = mock(Predicate.class);
        Predicate combinado = mock(Predicate.class);
        when(criteriaBuilder.greaterThanOrEqualTo(caminhoData, DE)).thenReturn(depois);
        when(criteriaBuilder.lessThanOrEqualTo(caminhoData, ATE)).thenReturn(antes);
        when(criteriaBuilder.and(new Predicate[]{depois, antes})).thenReturn(combinado); // a Specification usa a versão varargs de and()

        Predicate resultado = EncomendaSpecs.comData(DE, ATE, AGORA).toPredicate(root, query, criteriaBuilder);

        assertThat(resultado).isSameAs(combinado);
    }

    // ---------- comStatus ----------

    @Test
    void filtraPeloStatusInformado() {
        Path<Object> caminhoStatus = mock(Path.class);
        Predicate igual = mock(Predicate.class);
        when(root.get("status")).thenReturn(caminhoStatus);
        when(criteriaBuilder.equal(caminhoStatus, StatusEncomenda.ENTREGUE)).thenReturn(igual);

        Predicate resultado = EncomendaSpecs.comStatus(StatusEncomenda.ENTREGUE).toPredicate(root, query, criteriaBuilder);

        assertThat(resultado).isSameAs(igual);
    }

    @Test
    void semStatusNaoFiltraNada() {
        Predicate todas = mock(Predicate.class);
        when(criteriaBuilder.conjunction()).thenReturn(todas);

        Predicate resultado = EncomendaSpecs.comStatus(null).toPredicate(root, query, criteriaBuilder);

        assertThat(resultado).isSameAs(todas);
        verify(criteriaBuilder, never()).equal(any(), any(Object.class));
    }

    // ---------- dasUnidades ----------

    @Test
    void filtraPelasUnidadesInformadas() {
        Set<UUID> ids = Set.of(UUID.randomUUID(), UUID.randomUUID());
        Path<Object> unidade = mock(Path.class);
        Path<Object> idDaUnidade = mock(Path.class);
        Predicate dentro = mock(Predicate.class);
        when(root.get("unidadeDestino")).thenReturn(unidade);
        when(unidade.get("id")).thenReturn(idDaUnidade);
        when(idDaUnidade.in(ids)).thenReturn(dentro);

        Predicate resultado = EncomendaSpecs.dasUnidades(ids).toPredicate(root, query, criteriaBuilder);

        assertThat(resultado).isSameAs(dentro);
    }

    @Test
    void semUnidadesNaoDevolveNenhumaEncomenda() {
        Predicate nenhuma = mock(Predicate.class);
        when(criteriaBuilder.disjunction()).thenReturn(nenhuma);

        Predicate resultado = EncomendaSpecs.dasUnidades(Set.of()).toPredicate(root, query, criteriaBuilder);

        assertThat(resultado).isSameAs(nenhuma);
    }
}