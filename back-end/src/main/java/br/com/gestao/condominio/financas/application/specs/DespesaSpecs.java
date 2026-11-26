package br.com.gestao.condominio.financas.application.specs;

import br.com.gestao.condominio.financas.application.dtos.DespesaFiltroDTO;
import br.com.gestao.condominio.financas.domain.entities.Despesa;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;

public class DespesaSpecs {

    public static Specification<Despesa> comFiltro(DespesaFiltroDTO filtro) {
        return (root, query, criteriaBuilder) -> {
            if (filtro == null) {
                return criteriaBuilder.conjunction();
            }

            var predicates = new ArrayList<Predicate>();

            if (filtro.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), filtro.status()));
            }

            if (filtro.mes() != null) {
                LocalDate primeiroDia = filtro.mes().atDay(1);
                LocalDate ultimoDia = filtro.mes().atEndOfMonth();
                predicates.add(criteriaBuilder.between(root.<LocalDate>get("mesReferencia"), primeiroDia, ultimoDia));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
