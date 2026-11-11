package br.com.gestao.condominio.espacos.infrastructure;

import br.com.gestao.condominio.espacos.domain.Reserva;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface ReservaRepository extends JpaRepository<Reserva, UUID> {

    // Lista todas as reservas de um espaço em um dia
    List<Reserva> findByEspacoIdAndDataReserva(UUID espacoId, LocalDate dataReserva);

    // Checa se o turno específico já foi ocupado
    boolean existsByEspacoIdAndDataReservaAndTurnoId(UUID espacoId, LocalDate dataReserva, UUID turnoId);
}