package br.com.gestao.condominio.financas.domain.entities;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

/** Regras da entidade Cobranca (RF41, RF42). */
class CobrancaTest {

    private Cobranca novaCobranca() {
        return Cobranca.emitir(new UnidadeHabitacional(), new BigDecimal("333.33"), LocalDate.of(2026, 11, 25), YearMonth.of(2026, 11));
    }

    @Test
    void cobrancaNascePendenteSemTransacaoComOMesNoPrimeiroDia() {
        Cobranca cobranca = novaCobranca();

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
        assertThat(cobranca.getIdTransacao()).isNull();
        assertThat(cobranca.getDataPagamento()).isNull();
        assertThat(cobranca.getMesReferencia()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(cobranca.getValorBase()).isEqualByComparingTo("333.33");
        assertThat(cobranca.getDataVencimento()).isEqualTo(LocalDate.of(2026, 11, 25));
    }

    @Test
    void confirmarPagamentoMarcaComoPagaComADataInformada() {
        Cobranca cobranca = novaCobranca();

        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 20));

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 20));
    }
}
