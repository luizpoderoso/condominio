package br.com.gestao.condominio.portaria.application.specs;

import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class EncomendaSpecs {

    public static Specification<Encomenda> comData(Instant de, Instant ate, Instant agora) {
        return (root, query, cb) -> {
            List<Predicate> predicados = new ArrayList<>();

            // busca por encomendas depois da data inicial de busca
            if (de != null) {
                predicados.add(cb.greaterThanOrEqualTo(root.get("dataRecebimento"), de));
            }

            Instant fim = (ate != null)? ate: agora;
            predicados.add(cb.lessThanOrEqualTo(root.get("dataRecebimento"), fim));

            return cb.and(predicados.toArray(new Predicate[0]));
        };
    }

    public static Specification<Encomenda> dasUnidades(Set<UUID> idUnidadesDoRequisitante) {
        return (root, query, cb) -> {
            if (idUnidadesDoRequisitante.isEmpty()) {
                return cb.disjunction();
            }

            return root.get("unidadeDestino").get("id").in(idUnidadesDoRequisitante);
        };
    }

    public static Specification<Encomenda> comStatus(StatusEncomenda status) {
        return (root, query, cb) ->  {
            if (status == null) {
                return cb.conjunction();
            }
            return cb.equal(root.get("status"), status);        };
    }
}
