package br.com.gestao.condominio.portaria.domain.entities;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "encomenda")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Encomenda {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_encomenda")
    private UUID id;

    @Column(name = "descricao_adicional", length = 255)
    private String descricaoAdicional;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidade_habitacional", nullable = false)
    private UnidadeHabitacional unidade;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "porte_encomenda") // existe a possibilidade de deixar not null
    private PorteEncomenda porte;

    @Column(name = "data_recebimento")
    private LocalDateTime dataRecebimento = LocalDateTime.now();

    @Column(nullable = false)
    private StatusEncomenda status = StatusEncomenda.PENDENTE;
}
