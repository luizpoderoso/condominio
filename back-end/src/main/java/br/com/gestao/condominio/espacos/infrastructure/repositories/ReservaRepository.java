package br.com.gestao.condominio.espacos.infrastructure.repositories;

import br.com.gestao.condominio.espacos.domain.entities.Reserva;
import br.com.gestao.condominio.espacos.domain.enums.StatusReserva;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReservaRepository extends JpaRepository<Reserva, UUID>, JpaSpecificationExecutor<Reserva> {

    // Lista as reservas de um espaço em um dia com o status informado
    List<Reserva> findByEspacoIdAndDataReservaAndStatus(UUID espacoId, LocalDate dataReserva, StatusReserva status);

    // Checa se o turno específico já está ocupado por uma reserva com o status informado
    boolean existsByEspacoIdAndDataReservaAndTurnoIdAndStatus(UUID espacoId, LocalDate dataReserva, UUID turnoId, StatusReserva status);

    // Listagem de reservas: carrega espaço, turno e unidade numa única consulta
    @Override
    @EntityGraph(attributePaths = {"espaco", "turno", "unidade"})
    Page<Reserva> findAll(Specification<Reserva> spec, Pageable pageable);

    // Cancelamento: carrega o turno junto, necessário para validar o prazo
    @Override
    @EntityGraph(attributePaths = {"espaco", "turno", "unidade"})
    Optional<Reserva> findById(UUID id);

    // Turno com qualquer reserva (ativa ou cancelada) não pode ser removido nem alterado em Manter Espaços de Lazer
    boolean existsByTurnoId(UUID turnoId);

    // Reservas com o status informado a partir da data (inclusive): impedem a inativação do espaço de lazer
    boolean existsByEspacoIdAndStatusAndDataReservaGreaterThanEqual(UUID espacoId, StatusReserva status, LocalDate data);

    boolean existsByUnidadeIdAndStatusAndDataReservaGreaterThanEqual(UUID unidadeId, StatusReserva status, LocalDate data);
}
