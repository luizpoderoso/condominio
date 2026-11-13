package br.com.gestao.condominio.comunicacao.application.specs;

import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import jakarta.persistence.criteria.*;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Locale;
import java.util.UUID;

public class ChamadoSpecs {
    public static Specification<Chamado> comFiltro(
            ChamadoFiltroDTO filtro, ZoneId zona, Collection<UUID> unidadeIds) {

        return (root, query, cb) -> {
            var predicates = new ArrayList<Predicate>();

            if (unidadeIds != null) {
                if (unidadeIds.isEmpty()) {
                    predicates.add(cb.disjunction());   // evita "IN ()", SQL inválido
                } else {
                    predicates.add(root.get("unidade").get("id").in(unidadeIds));
                }
            }

            if (filtro != null) {
                if (filtro.titulo() != null && !filtro.titulo().isBlank()) {
                    String padrao = "%" + escapar(filtro.titulo().trim().toLowerCase(Locale.ROOT)) + "%";
                    predicates.add(cb.like(cb.lower(root.get("titulo")), padrao, '\\'));
                }

                if (filtro.de() != null) {
                    Instant inicio = filtro.de().atStartOfDay(zona).toInstant();
                    predicates.add(cb.greaterThanOrEqualTo(root.<Instant>get("dataAbertura"), inicio));
                }

                if (filtro.ate() != null) {
                    Instant fimExclusivo = filtro.ate().plusDays(1).atStartOfDay(zona).toInstant();
                    predicates.add(cb.lessThan(root.<Instant>get("dataAbertura"), fimExclusivo));
                }
            }

            ordenarPorPrioridade(root, query, cb);
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static void ordenarPorPrioridade(Root<Chamado> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        if (query.getResultType() == Long.class || query.getResultType() == long.class) {
            return;
        }
        Expression<Integer> prioridade = cb.<Integer>selectCase()
                .when(cb.equal(root.get("status"), StatusChamado.ABERTO), StatusChamado.ABERTO.prioridade())
                .when(cb.equal(root.get("status"), StatusChamado.EM_ANDAMENTO), StatusChamado.EM_ANDAMENTO.prioridade())
                .when(cb.equal(root.get("status"), StatusChamado.FINALIZADO), StatusChamado.FINALIZADO.prioridade())
                .otherwise(StatusChamado.CANCELADO.prioridade());
        query.orderBy(cb.asc(prioridade), cb.asc(root.get("dataAbertura")));
    }

    private static String escapar(String texto) {
        return texto.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
