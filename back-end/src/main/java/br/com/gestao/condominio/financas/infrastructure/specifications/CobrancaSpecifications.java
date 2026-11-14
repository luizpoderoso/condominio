package br.com.gestao.condominio.financas.infrastructure.specifications;

import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;

/** Filtros combináveis da listagem de cobranças (RF45). */
public final class CobrancaSpecifications {

    private CobrancaSpecifications() {
    }

    public static Specification<Cobranca> daUnidade(UUID idUnidade) {
        return (root, query, cb) -> cb.equal(root.get("unidade").get("id"), idUnidade);
    }

    /** Restringe às unidades informadas; sem nenhuma unidade, não devolve nada (evita "IN ()", que é SQL inválido). */
    public static Specification<Cobranca> dasUnidades(Collection<UUID> idsUnidades) {
        return (root, query, cb) -> idsUnidades.isEmpty()
                ? cb.disjunction()
                : root.get("unidade").get("id").in(idsUnidades);
    }

    public static Specification<Cobranca> comStatus(StatusCobranca status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Cobranca> comStatusInadimplenciaUnidade(StatusInadimplencia statusInadimplencia) {
        return (root, query, cb) -> cb.equal(root.get("unidade").get("statusInadimplencia"), statusInadimplencia);
    }

    public static Specification<Cobranca> doMesReferencia(LocalDate mesReferencia) {
        return (root, query, cb) -> cb.equal(root.get("mesReferencia"), mesReferencia);
    }

    public static Specification<Cobranca> vencendoAPartirDe(LocalDate inicio) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("dataVencimento"), inicio);
    }

    public static Specification<Cobranca> vencendoAte(LocalDate fim) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("dataVencimento"), fim);
    }
}
