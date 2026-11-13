package br.com.gestao.condominio.espacos.infrastructure.specifications;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

// Filtros combináveis da listagem de unidades habitacionais (RF27)
public final class UnidadeHabitacionalSpecifications {

    private UnidadeHabitacionalSpecifications() {
    }

    // Nome ou bloco contendo o termo, sem diferenciar maiúsculas de minúsculas
    public static Specification<UnidadeHabitacional> nomeOuBlocoContem(String termo) {
        String padrao = "%" + termo.trim().toLowerCase(Locale.ROOT) + "%";
        return (unidade, query, cb) -> cb.or(
                cb.like(cb.lower(unidade.get("nome")), padrao),
                cb.like(cb.lower(unidade.get("bloco")), padrao));
    }

    public static Specification<UnidadeHabitacional> comStatus(StatusAtividade status) {
        return (unidade, query, cb) -> cb.equal(unidade.get("statusAtividade"), status);
    }
}
