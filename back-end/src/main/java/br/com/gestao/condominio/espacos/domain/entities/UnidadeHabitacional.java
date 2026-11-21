package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

// Importar a classe Usuario do Módulo de Identidade
import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "unidade_habitacional", uniqueConstraints = {
    @UniqueConstraint(name = "uk_unidade_bloco", columnNames = {"nome", "bloco"})
})
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UnidadeHabitacional {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_unidade")
    private UUID id;

    @Column(nullable = false, length = 10)
    private String nome;

    @Column(nullable = false, length = 20)
    private String bloco;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status_atividade", nullable = false)
    private StatusAtividade statusAtividade;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status_inadimplencia", nullable = false)
    private StatusInadimplencia statusInadimplencia;

    @OneToMany(mappedBy = "unidade", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VinculoHabitacional> vinculos = new ArrayList<>();

    /**
     * Cadastra uma nova unidade. Toda unidade nasce ativa e adimplente
     */
    public static UnidadeHabitacional cadastrar(String nome, String bloco) {
        UnidadeHabitacional unidade = new UnidadeHabitacional();
        unidade.nome = nome;
        unidade.bloco = bloco;
        unidade.statusAtividade = StatusAtividade.ATIVO;
        unidade.statusInadimplencia = StatusInadimplencia.ADIMPLENTE;
        return unidade;
    }

    /** Reativa a unidade. */
    public void ativar() {
        if (estaAtiva())
            throw new ConflitoException("A unidade habitacional já está ativa");

        this.statusAtividade = StatusAtividade.ATIVO;
    }

    /**
     * Inativa a unidade (soft delete): o registro e o histórico de reservas são preservados,
     * mas a unidade deixa de poder solicitar novas reservas.
     * Não é permitido enquanto a unidade tiver reservas ativas de hoje em diante.
     */
    public void inativar(boolean possuiReservasFuturas) {
        if (!estaAtiva())
            throw new ConflitoException("A unidade habitacional já está inativa");

        if (possuiReservasFuturas)
            throw new ConflitoException("A unidade habitacional possui reservas ativas a partir de hoje e não pode ser inativada");

        this.statusAtividade = StatusAtividade.INATIVO;
    }

    public void marcarComoAdimplente() {
        this.statusInadimplencia = StatusInadimplencia.ADIMPLENTE;
    }

    public void marcarComoInadimplente(){
        this.statusInadimplencia = StatusInadimplencia.INADIMPLENTE;
    }

    /** Só unidades ativas e sem pendências financeiras podem solicitar reservas. */
    public void garantirQuePodeReservar() {
        if (!estaAtiva())
            throw new RegraDeNegocioException("É necessário possuir vínculo com uma unidade habitacional ativa. Procure a administração.");
        if (statusInadimplencia == StatusInadimplencia.INADIMPLENTE)
            throw new RegraDeNegocioException("Unidade com pendências financeiras");
    }

    public boolean estaAtiva() {
        return this.statusAtividade == StatusAtividade.ATIVO;
    }

    /**
     * Método utilitário para navegação:
     * Retorna a lista de usuários (moradores) associados a esta unidade.
     */
    public List<Usuario> getUsuarios() {
        return vinculos.stream()
                .map(VinculoHabitacional::getUsuario)
                .toList();
    }

    public void registrarAdimplencia(){
        this.statusInadimplencia = StatusInadimplencia.ADIMPLENTE;
    }
}