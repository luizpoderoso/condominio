package br.com.gestao.condominio.financas.domain.entities;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

// Importar a classe UnidadeHabitacional do Módulo de Espaços
import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@Entity
@Table(name = "cobranca", uniqueConstraints = {
    @UniqueConstraint(name = "uk_cobranca_transacao", columnNames = {"id_transacao"}),
    @UniqueConstraint(name = "uk_cobranca_unidade_mes", columnNames = {"id_unidade", "mes_referencia"})
})
@Getter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Cobranca {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_cobranca")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_unidade", nullable = false)
    private UnidadeHabitacional unidade;

    @Column(name = "id_transacao", length = 255)
    private String idTransacao;

    @Column(name = "valor_base", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorBase;

    @Column(name = "data_vencimento", nullable = false)
    private LocalDate dataVencimento;

    @Column(name = "mes_referencia", nullable = false)
    private LocalDate mesReferencia;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusCobranca status;

    @Column(name = "data_pagamento")
    private LocalDate dataPagamento;

    /** Emissão: nasce pendente, com o mês gravado no primeiro dia e sem transação (o gateway a preenche no pagamento). */
    /** A data de vencimento de uma nova cobrança não pode ser anterior ao dia da emissão. */
    public static void validarVencimento(LocalDate dataVencimento, LocalDate hoje) {
        if (dataVencimento.isBefore(hoje))
            throw new RegraDeNegocioException("A data de vencimento não pode ser anterior à data de hoje.");
    }

    public static Cobranca emitir(UnidadeHabitacional unidade, BigDecimal valorBase, LocalDate dataVencimento, YearMonth mesReferencia, LocalDate hoje) {
        validarVencimento(dataVencimento, hoje);
        Cobranca cobranca = new Cobranca();
        cobranca.unidade = unidade;
        cobranca.valorBase = valorBase;
        cobranca.dataVencimento = dataVencimento;
        cobranca.mesReferencia = mesReferencia.atDay(1);
        cobranca.status = StatusCobranca.PENDENTE;
        return cobranca;
    }

    /** Pagamento online: só pode ser iniciado para cobrança ainda não paga e com valor a pagar. */
    public void garantirQuePodeSerPaga() {
        if (estaPaga())
            throw new ConflitoException("Esta cobrança já está paga");
        if (valorBase.signum() <= 0)
            throw new RegraDeNegocioException("Esta cobrança não possui valor a pagar");
    }

    /**
     * Baixa manual feita pelo Administrador: a data de pagamento não pode ser futura
     * nem anterior ao mês de referência da cobrança.
     */
    public void registrarBaixaManual(LocalDate dataPagamento, LocalDate hoje) {
        if (estaPaga())
            throw new ConflitoException("Esta cobrança já está paga");
        if (dataPagamento.isAfter(hoje))
            throw new RegraDeNegocioException("A data de pagamento não pode ser futura");
        if (dataPagamento.isBefore(mesReferencia))
            throw new RegraDeNegocioException("A data de pagamento não pode ser anterior ao mês de referência");

        confirmarPagamento(dataPagamento);
    }

    /**
     * Marca a cobrança como paga. Usado também pela confirmação do gateway (webhook), que não passa
     * pelas regras de data da baixa manual: o pagamento online pode ocorrer antes do mês de referência.
     */
    public void confirmarPagamento(LocalDate dataPagamento) {
        this.status = StatusCobranca.PAGA;
        this.dataPagamento = dataPagamento;
    }

    public boolean estaPaga() {
        return status == StatusCobranca.PAGA;
    }

    public void registrarTransacao(String idTransacao) {
        if (estaPaga())
            throw new RegraDeNegocioException("A cobrança já está paga.");
        this.idTransacao = idTransacao;
    }

    public void liberarParaNovaTentativa() {
        if (!estaPaga())
            this.idTransacao = null;
    }
}
