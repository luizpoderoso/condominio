package br.com.gestao.condominio.comunicacao.application.specs;

import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fluxo de listagem de chamados
 * Confere o que a Specification monta, sem banco: restrição por unidade e ordenação.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
class ChamadoSpecsTest {

    private static final ZoneId FORTALEZA = ZoneId.of("America/Fortaleza");
    private static final ChamadoFiltroDTO SEM_FILTRO = new ChamadoFiltroDTO(null, null, null);

    Root<Chamado> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path<Object> caminhoIdUnidade;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        Path<Object> caminhoUnidade = mock(Path.class);
        caminhoIdUnidade = mock(Path.class);
        when(root.get("unidade")).thenReturn(caminhoUnidade);
        when(caminhoUnidade.get("id")).thenReturn(caminhoIdUnidade);
    }

    @Test
    void restringeAsUnidadesInformadas() {
        Set<UUID> unidades = Set.of(UUID.randomUUID(), UUID.randomUUID());

        ChamadoSpecs.comFiltro(SEM_FILTRO, FORTALEZA, unidades).toPredicate(root, query, criteriaBuilder);

        verify(caminhoIdUnidade).in(unidades);
    }

    @Test
    void moradorSemUnidadeNaoRecebeNadaEEvitaInVazio() {
        ChamadoSpecs.comFiltro(SEM_FILTRO, FORTALEZA, Set.of()).toPredicate(root, query, criteriaBuilder);

        // "IN ()" é SQL inválido: a Specification troca por uma condição sempre falsa
        verify(criteriaBuilder).disjunction();
        verify(caminhoIdUnidade, never()).in(any(java.util.Collection.class));
    }

    @Test
    void consultaDeListagemOrdenaPorPrioridadeDoStatusEDataDeAbertura() {
        when(query.getResultType()).thenReturn((Class) Chamado.class);

        ChamadoSpecs.comFiltro(SEM_FILTRO, FORTALEZA, null).toPredicate(root, query, criteriaBuilder);

        verify(query).orderBy(any(Order.class), any(Order.class));
    }

    @Test
    void consultaDeContagemDaPaginacaoNaoPodeTerOrderBy() {
        when(query.getResultType()).thenReturn((Class) Long.class);

        ChamadoSpecs.comFiltro(SEM_FILTRO, FORTALEZA, null).toPredicate(root, query, criteriaBuilder);

        // O Spring reaproveita a Specification no COUNT, onde ORDER BY quebra a consulta
        verify(query, never()).orderBy(any(Order.class), any(Order.class));
    }
}
