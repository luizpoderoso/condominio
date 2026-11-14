package br.com.gestao.condominio.financas.domain.entities;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras da entidade Despesa (RF36, RF38, RF39). */
class DespesaTest {

    private Despesa novaDespesa() {
        return Despesa.criar(new BigDecimal("1500.00"), "Conta de energia", YearMonth.of(2026, 11));
    }

    @Test
    void despesaNasceAtivaComOMesGravadoNoPrimeiroDia() {
        Despesa despesa = novaDespesa();

        assertThat(despesa.getStatus()).isEqualTo(StatusDespesa.ATIVA);
        assertThat(despesa.getMesReferencia()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(despesa.getValor()).isEqualByComparingTo("1500.00");
        assertThat(despesa.getDetalhes()).isEqualTo("Conta de energia");
    }

    @Test
    void atualizaValorDetalhesEMesDeUmaDespesaAtiva() {
        Despesa despesa = novaDespesa();

        despesa.atualizarDespesa(new BigDecimal("1800.00"), "Conta de energia reajustada", YearMonth.of(2026, 12));

        assertThat(despesa.getValor()).isEqualByComparingTo("1800.00");
        assertThat(despesa.getDetalhes()).isEqualTo("Conta de energia reajustada");
        assertThat(despesa.getMesReferencia()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(despesa.getStatus()).isEqualTo(StatusDespesa.ATIVA);
    }

    @Test
    void despesaInativaNaoPodeSerAtualizadaENadaMuda() {
        Despesa despesa = novaDespesa();
        despesa.inativarDespesa();

        assertThatThrownBy(() -> despesa.atualizarDespesa(new BigDecimal("1.00"), "Outro", YearMonth.of(2027, 1)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(despesa.getValor()).isEqualByComparingTo("1500.00");
        assertThat(despesa.getDetalhes()).isEqualTo("Conta de energia");
        assertThat(despesa.getMesReferencia()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void inativaUmaVezEDaConflitoNaSegunda() {
        Despesa despesa = novaDespesa();

        despesa.inativarDespesa();

        assertThat(despesa.getStatus()).isEqualTo(StatusDespesa.INATIVA);
        assertThatThrownBy(despesa::inativarDespesa).isInstanceOf(ConflitoException.class);
    }
}
