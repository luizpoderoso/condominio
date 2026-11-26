package br.com.gestao.condominio.comunicacao.domain.entities;

import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "chamado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Chamado {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_chamado")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_unidade", nullable = false, updatable = false)
    private UnidadeHabitacional unidade;

    @Column(name = "titulo", nullable = false, length = 100)
    private String titulo;

    @Column(name = "descricao", nullable = false, columnDefinition = "TEXT")
    private String descricao;

    @Column(name = "data_abertura", nullable = false, updatable = false)
    private Instant dataAbertura;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false, columnDefinition = "status_chamado")
    private StatusChamado status;

    @OneToMany(mappedBy = "chamado", cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @OrderBy("dataAlteracao ASC")
    @Getter(AccessLevel.NONE)
    private List<HistoricoDeChamado> historico = new ArrayList<>();

    public static Chamado abrir(UnidadeHabitacional unidade, String titulo, String descricao, Instant agora) {
        Chamado chamado = new Chamado();
        chamado.unidade = unidade;
        chamado.titulo = titulo;
        chamado.descricao = descricao;
        chamado.dataAbertura = agora;
        chamado.status = StatusChamado.ABERTO;
        return chamado;
    }

    public List<HistoricoDeChamado> getHistorico() {
        return Collections.unmodifiableList(historico);
    }

    public List<StatusChamado> getStatusDisponiveis() {
        return List.copyOf(status.transicoesPermitidas());
    }

    public void atualizarStatus(StatusChamado novoStatus, Instant agora) {
        if (!status.podeIrPara(novoStatus)) {
            throw new RegraDeNegocioException(
                    "Transição de status inválida: " + status + " -> " + novoStatus);
        }
        this.status = novoStatus;
        this.historico.add(new HistoricoDeChamado(this, novoStatus, agora));
    }
}
