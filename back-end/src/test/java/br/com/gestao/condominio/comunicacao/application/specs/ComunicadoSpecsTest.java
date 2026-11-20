package br.com.gestao.condominio.comunicacao.application.specs;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fluxo de listagem de comunicados
 * Verifica que filtro vira predicado (sem banco): complementa os testes de integração das Specifications.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
class ComunicadoSpecsTest {

    private static final ZoneId FORTALEZA = ZoneId.of("America/Fortaleza"); // UTC-3, sem horário de verão

    Root<Comunicado> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path<Object> caminhoStatus;
    Path<Instant> caminhoData;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        caminhoStatus = mock(Path.class);
        caminhoData = mock(Path.class);
        when(root.get("status")).thenReturn(caminhoStatus);
        when(root.<Instant>get("dataPublicacao")).thenReturn(caminhoData);
    }

    private void aplicar(ComunicadoFiltroDTO filtro) {
        Specification<Comunicado> spec = ComunicadoSpecs.comFiltro(filtro, FORTALEZA);
        spec.toPredicate(root, query, criteriaBuilder);
    }

    @Test
    void dataInicialComecaAMeiaNoiteNoFusoDoCondominio() {
        aplicar(new ComunicadoFiltroDTO(null, LocalDate.of(2026, 11, 10), null));

        // 00:00 de 10/11 em Fortaleza (UTC-3) = 03:00Z, inclusivo
        verify(criteriaBuilder).greaterThanOrEqualTo(caminhoData, Instant.parse("2026-11-10T03:00:00Z"));
    }

    @Test
    void dataFinalIncluiODiaTodoUsandoOLimiteExclusivoDoDiaSeguinte() {
        aplicar(new ComunicadoFiltroDTO(null, null, LocalDate.of(2026, 11, 12)));

        // "até 12/11" vale até 23:59:59 do dia 12: limite exclusivo é 00:00 de 13/11 = 03:00Z
        verify(criteriaBuilder).lessThan(caminhoData, Instant.parse("2026-11-13T03:00:00Z"));
    }
}
