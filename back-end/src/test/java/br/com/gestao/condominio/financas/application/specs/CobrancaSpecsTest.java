package br.com.gestao.condominio.financas.application.specs;

import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SuppressWarnings({"unchecked", "rawtypes"})
class CobrancaSpecsTest {

    Root<Cobranca> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path<Object> idUnidade;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        Path<Object> unidade = mock(Path.class);
        idUnidade = mock(Path.class);
        when(root.get("unidade")).thenReturn(unidade);
        when(unidade.get("id")).thenReturn(idUnidade);
    }

    @Test
    void restringeAsUnidadesInformadas() {
        Set<UUID> unidades = Set.of(UUID.randomUUID(), UUID.randomUUID());

        CobrancaSpecs.dasUnidades(unidades).toPredicate(root, query, criteriaBuilder);

        verify(idUnidade).in(unidades);
    }

    @Test
    void semNenhumaUnidadeNaoDevolveNadaEEvitaInVazio() {
        CobrancaSpecs.dasUnidades(Set.of()).toPredicate(root, query, criteriaBuilder);

        // "IN ()" é SQL inválido: troca por uma condição sempre falsa
        verify(criteriaBuilder).disjunction();
        verify(idUnidade, never()).in(any(Collection.class));
    }
}
