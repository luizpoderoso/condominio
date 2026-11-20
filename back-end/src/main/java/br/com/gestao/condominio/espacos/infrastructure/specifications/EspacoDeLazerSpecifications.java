package br.com.gestao.condominio.espacos.infrastructure.specifications;

import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

// Filtros combináveis da listagem de espaços de lazer
public final class EspacoDeLazerSpecifications {

    private EspacoDeLazerSpecifications() {
    }

    // Nome contendo o termo, sem diferenciar maiúsculas de minúsculas
    public static Specification<EspacoDeLazer> nomeContem(String termo) {
        String padrao = "%" + termo.trim().toLowerCase(Locale.ROOT) + "%";
        return (espaco, query, criteriaBuilder) -> criteriaBuilder.like(criteriaBuilder.lower(espaco.get("nome")), padrao);
    }

    public static Specification<EspacoDeLazer> comStatus(StatusAtividade status) {
        return (espaco, query, criteriaBuilder) -> criteriaBuilder.equal(espaco.get("status"), status);
    }
}
