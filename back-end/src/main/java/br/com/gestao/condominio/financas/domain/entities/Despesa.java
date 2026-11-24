package br.com.gestao.condominio.financas.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

@Entity
@Table(name = "despesa")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Despesa {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_despesa")
    private UUID id;

    @DecimalMin(value = "0.00", inclusive = false)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 255)
    private String detalhes;

    @Column(name = "mes_referencia", nullable = false)
    private LocalDate mesReferencia;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusDespesa status;

    public static Despesa criar(BigDecimal valor, String detalhes, YearMonth mesReferencia) {
        Despesa despesa = new Despesa();
        despesa.valor = valor;
        despesa.detalhes = detalhes;
        despesa.mesReferencia = mesReferencia.atDay(1);
        despesa.status = StatusDespesa.ATIVA;
        return despesa;
    }

    public void atualizarDespesa(BigDecimal valor, String detalhes, YearMonth mesReferencia) {
        if (status == StatusDespesa.INATIVA)
            throw new RegraDeNegocioException("Não é possível alterar uma despesa inativa");

        this.valor = valor;
        this.detalhes = detalhes;
        this.mesReferencia = mesReferencia.atDay(1);
    }

    public void inativarDespesa() {
        if (status == StatusDespesa.INATIVA)
            throw new ConflitoException("A despesa já está inativa");

        this.status = StatusDespesa.INATIVA;
    }
}
