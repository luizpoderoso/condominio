package br.com.gestao.condominio.portaria.domain.entities;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@NoArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(
        name = "visita",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_visita_duplicada", columnNames = {"id_visitante", "id_unidade", "data_visita"})
        }
)
public class Visita {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_visita")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_visitante", nullable = false)
    private Visitante visitante;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidadeDestino;

    @Column(name = "data_visita", nullable = false)
    private Instant dataEHoraVisita;
}

// CONSTRAINT uk_visita_duplicada UNIQUE (id_visitante, id_unidade, data_visita)