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
@Table(name = "visita")
public class Visita {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_encomenda")
    private UUID id;

    @ManyToOne
    @JoinColumn(name = "id_visitante", nullable = false)
    private Visitante visitante;


    @ManyToOne
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidadeDestino;

    @Column(name = "data_visita")
    private Instant dataEHoraVisita;

    public static Visita registrar(Visitante visitante, UnidadeHabitacional unidadeDestino, Instant dataEHoraVisita) {
        Visita novaVisita = new Visita();
        novaVisita.setVisitante(visitante);
        novaVisita.setUnidadeDestino(unidadeDestino);
        novaVisita.setDataEHoraVisita(dataEHoraVisita);
        return novaVisita;
    }
}
