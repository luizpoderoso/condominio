package br.com.gestao.condominio.identidade.domain.entities;

import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.util.UUID;

@Entity
@Table(
        name = "papel_usuario",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_usuario_papel", columnNames = {"id_usuario", "papel"})
        })
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class PapelUsuario {
    public PapelUsuario(Papel papel) {
        this.papel = papel;
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_papel")
    private UUID id;

    @Column(name = "id_usuario", insertable = false, updatable = false)
    private UUID idUsuario;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private Papel papel;
}
