package br.com.gestao.condominio.espacos.infrastructure.specifications;

import br.com.gestao.condominio.espacos.domain.entities.Reserva;
import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.UUID;

/** Filtros combináveis da listagem de reservas. */
public final class ReservaSpecifications {

    private ReservaSpecifications() {
    }

    /** Reservas de unidades às quais o usuário está vinculado. */
    public static Specification<Reserva> deUnidadesDoUsuario(UUID idUsuario) {
        return (reserva, query, criteriaBuilder) -> {
            Subquery<Integer> vinculo = query.subquery(Integer.class);
            Root<VinculoHabitacional> vinculoHabitacional = vinculo.from(VinculoHabitacional.class);
            vinculo.select(criteriaBuilder.literal(1)).where(
                    criteriaBuilder.equal(vinculoHabitacional.get("unidade"), reserva.get("unidade")),
                    criteriaBuilder.equal(vinculoHabitacional.get("usuario").get("id"), idUsuario));
            return criteriaBuilder.exists(vinculo);
        };
    }

    public static Specification<Reserva> daUnidade(UUID idUnidade) {
        return (reserva, query, criteriaBuilder) -> criteriaBuilder.equal(reserva.get("unidade").get("id"), idUnidade);
    }

    public static Specification<Reserva> aPartirDe(LocalDate dataInicio) {
        return (reserva, query, criteriaBuilder) -> criteriaBuilder.greaterThanOrEqualTo(reserva.get("dataReserva"), dataInicio);
    }

    public static Specification<Reserva> ate(LocalDate dataFim) {
        return (reserva, query, criteriaBuilder) -> criteriaBuilder.lessThanOrEqualTo(reserva.get("dataReserva"), dataFim);
    }
}
