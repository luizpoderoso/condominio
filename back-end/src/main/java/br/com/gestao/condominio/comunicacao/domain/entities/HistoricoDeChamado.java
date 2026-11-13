package br.com.gestao.condominio.comunicacao.domain.entities;

import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "historico_chamado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HistoricoDeChamado {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_historico")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_chamado", nullable = false, updatable = false)
    private Chamado chamado;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status_registrado", nullable = false, updatable = false)
    private StatusChamado statusRegistrado;

    @Column(name = "data_alteracao", nullable = false, updatable = false)
    private Instant dataAlteracao;

    HistoricoDeChamado(Chamado chamado, StatusChamado statusRegistrado, Instant dataAlteracao) {
        this.chamado = chamado;
        this.statusRegistrado = statusRegistrado;
        this.dataAlteracao = dataAlteracao;
    }
}
