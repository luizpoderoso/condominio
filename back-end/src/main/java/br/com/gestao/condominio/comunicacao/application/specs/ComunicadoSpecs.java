package br.com.gestao.condominio.comunicacao.application.specs;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;

public class ComunicadoSpecs {
    public static Specification<Comunicado> comFiltro(ComunicadoFiltroDTO filtro, ZoneId zona) {
        return (root, query, criteriaBuilder) -> {
            if (filtro == null) {
                return criteriaBuilder.conjunction();
            }

            var predicates = new ArrayList<Predicate>();

            if (filtro.status() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), filtro.status()));
            }

            if (filtro.de() != null) {
                Instant inicio = filtro.de().atStartOfDay(zona).toInstant();
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.<Instant>get("dataPublicacao"), inicio));
            }

            if (filtro.ate() != null) {
                Instant fim = filtro.ate().plusDays(1).atStartOfDay(zona).toInstant();
                predicates.add(criteriaBuilder.lessThan(root.<Instant>get("dataPublicacao"), fim));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
