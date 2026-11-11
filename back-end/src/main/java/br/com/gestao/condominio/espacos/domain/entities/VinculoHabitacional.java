package br.com.gestao.condominio.espacos.domain.entities;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

import org.hibernate.annotations.UuidGenerator;

// Importar a classe Usuario do Módulo de Identidade
import br.com.gestao.condominio.identidade.domain.entities.Usuario;

@Entity
@Table(name = "vinculo_habitacional", uniqueConstraints = {
    @UniqueConstraint(name = "uk_usuario_unidade", columnNames = {"id_usuario", "id_unidade"})
})
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class VinculoHabitacional {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_vinculo")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidade;
}