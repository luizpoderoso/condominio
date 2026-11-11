package br.com.gestao.condominio.espacos.infrastructure;

import br.com.gestao.condominio.espacos.domain.Reserva;
import br.com.gestao.condominio.espacos.domain.StatusReserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ReservaRepository extends JpaRepository<Reserva, UUID> {

    // Lista as reservas de um espaço em um dia com o status informado
    List<Reserva> findByEspacoIdAndDataReservaAndStatus(UUID espacoId, LocalDate dataReserva, StatusReserva status);

    // Checa se o turno específico já está ocupado por uma reserva com o status informado
    boolean existsByEspacoIdAndDataReservaAndTurnoIdAndStatus(UUID espacoId, LocalDate dataReserva, UUID turnoId, StatusReserva status);
}
