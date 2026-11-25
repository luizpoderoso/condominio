package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.espacos.domain.enums.StatusReserva;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "reserva")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Reserva {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_reserva")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_espaco", nullable = false)
    private EspacoDeLazer espaco;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_turno", nullable = false)
    private Turno turno;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidade;

    @Column(name = "data_reserva", nullable = false)
    private LocalDate dataReserva;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusReserva status;

    /** Antecedência mínima para cancelar uma reserva. */
    public static final Duration ANTECEDENCIA_MINIMA_CANCELAMENTO = Duration.ofHours(1);

    public boolean estaAtiva() {
        return status == StatusReserva.ATIVA;
    }

    /** Data e hora em que a reserva começa (data da reserva + início do turno). */
    public LocalDateTime getInicio() {
        return LocalDateTime.of(dataReserva, turno.getHorarioInicio());
    }

    /** Só é possível reservar um turno que ainda não começou. */
    public void garantirQueAindaNaoComecou(LocalDateTime agora) {
        if (!agora.isBefore(getInicio())) {
            throw new RegraDeNegocioException("Este turno já começou. Escolha outro turno ou outra data.");
        }
    }

    /**
     * O cancelamento só é permitido se faltar pelo menos 1 hora para o início da reserva.
     * Reservas que já começaram ou já passaram também não podem ser canceladas.
     */
    public boolean validarPrazoCancelamento(LocalDateTime agora) {
        return !agora.isAfter(getInicio().minus(ANTECEDENCIA_MINIMA_CANCELAMENTO));
    }

    /**
     * Altera o status da reserva para CANCELADA, liberando o turno para novas reservas.
     * Só é permitido para reservas ativas e com pelo menos 1 hora de antecedência do início.
     */
    public void cancelar(LocalDateTime agora) {
        if (!estaAtiva()) {
            throw new RegraDeNegocioException("Esta reserva já está cancelada.");
        }
        if (!validarPrazoCancelamento(agora)) {
            throw new RegraDeNegocioException(
                    "O prazo para cancelamento expirou: as reservas só podem ser canceladas com pelo menos 1 hora de antecedência.");
        }
        this.status = StatusReserva.CANCELADA;
    }
}