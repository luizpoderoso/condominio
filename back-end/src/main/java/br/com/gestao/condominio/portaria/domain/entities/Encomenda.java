package br.com.gestao.condominio.portaria.domain.entities;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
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

import java.time.Instant;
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidadeDestino;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column // existe a possibilidade de deixar not null
    private PorteEncomenda porte;

    @Column(name = "data_recebimento")
    private Instant dataRecebimento;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusEncomenda status = StatusEncomenda.PENDENTE;

    public static Encomenda registrar(UnidadeHabitacional unidadeDestino,String descricaoAdicional, PorteEncomenda porte, Instant dataRecebimento) {
        Encomenda novaEncomenda = new Encomenda();
        novaEncomenda.setDescricaoAdicional(descricaoAdicional);
        novaEncomenda.setUnidadeDestino(unidadeDestino);
        novaEncomenda.setPorte(porte);
        novaEncomenda.setDataRecebimento(dataRecebimento);
        return novaEncomenda;
    }

    public void atualizarStatus(StatusEncomenda status) {
        if (this.status != StatusEncomenda.PENDENTE) {
            throw new RegraDeNegocioException(String.format("Não é permitida alteração de status de uma encomenda com status %s.", this.status));
        }

        this.setStatus(status);
    }
}
