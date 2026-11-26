package br.com.gestao.condominio.financas.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras da entidade Cobranca. */
class CobrancaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 20);

    private Cobranca novaCobranca() {
        return Cobranca.emitir(new UnidadeHabitacional(), new BigDecimal("333.33"), LocalDate.of(2026, 11, 25), YearMonth.of(2026, 11), HOJE);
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
    void naoEmiteCobrancaComVencimentoAnteriorAHoje() {
        assertThatThrownBy(() -> Cobranca.emitir(new UnidadeHabitacional(), new BigDecimal("333.33"),
                HOJE.minusDays(1), YearMonth.of(2026, 11), HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data de vencimento não pode ser anterior à data de hoje.");
    }

    @Test
    void emiteCobrancaComVencimentoHojeOuNoFuturo() {
        assertThat(Cobranca.emitir(new UnidadeHabitacional(), new BigDecimal("333.33"), HOJE, YearMonth.of(2026, 11), HOJE)
                .getDataVencimento()).isEqualTo(HOJE);
        assertThat(Cobranca.emitir(new UnidadeHabitacional(), new BigDecimal("333.33"), HOJE.plusDays(5), YearMonth.of(2026, 11), HOJE)
                .getDataVencimento()).isEqualTo(HOJE.plusDays(5));
    }

    @Test
    void confirmarPagamentoMarcaComoPagaComADataInformada() {
        Cobranca cobranca = novaCobranca();

        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 20));

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 20));
    }

    @Test
    void cobrancaPendenteComValorPodeSerPaga() {
        novaCobranca().garantirQuePodeSerPaga(); // não lança
    }

    @Test
    void naoPodeSerPagaSeJaEstiverPaga() {
        Cobranca cobranca = novaCobranca();
        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 20));

        assertThatThrownBy(cobranca::garantirQuePodeSerPaga)
                .isInstanceOf(ConflitoException.class)
                .hasMessage("Esta cobrança já está paga");
    }

    @Test
    void naoPodeSerPagaSemValor() {
        Cobranca cobranca = Cobranca.emitir(new UnidadeHabitacional(), BigDecimal.ZERO, LocalDate.of(2026, 11, 25), YearMonth.of(2026, 11), HOJE);

        assertThatThrownBy(cobranca::garantirQuePodeSerPaga)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Esta cobrança não possui valor a pagar");
    }

    @Test
    void baixaManualMarcaComoPagaNaDataInformada() {
        Cobranca cobranca = novaCobranca();

        cobranca.registrarBaixaManual(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 20));

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 1));
    }

    @Test
    void baixaManualRecusaCobrancaJaPaga() {
        Cobranca cobranca = novaCobranca();
        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 10));

        assertThatThrownBy(() -> cobranca.registrarBaixaManual(LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 20)))
                .isInstanceOf(ConflitoException.class);
        assertThat(cobranca.getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 10));
    }

    @Test
    void baixaManualRecusaDataFutura() {
        Cobranca cobranca = novaCobranca();

        assertThatThrownBy(() -> cobranca.registrarBaixaManual(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 20)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data de pagamento não pode ser futura");
        assertThat(cobranca.estaPaga()).isFalse();
    }

    @Test
    void baixaManualRecusaDataAnteriorAoMesDeReferencia() {
        Cobranca cobranca = novaCobranca();

        assertThatThrownBy(() -> cobranca.registrarBaixaManual(LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 20)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("A data de pagamento não pode ser anterior ao mês de referência");
        assertThat(cobranca.estaPaga()).isFalse();
    }

    @Test
    void registrarTransacaoNaoAlteraOStatus() {
        Cobranca cobranca = novaCobranca();

        cobranca.registrarTransacao("TX-1");

        assertThat(cobranca.getIdTransacao()).isEqualTo("TX-1");
        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
    }

    @Test
    void naoRegistraTransacaoEmCobrancaPaga() {
        Cobranca cobranca = novaCobranca();
        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 20));

        assertThatThrownBy(() -> cobranca.registrarTransacao("TX-1")).isInstanceOf(RegraDeNegocioException.class);
    }

    @Test
    void liberarParaNovaTentativaLimpaATransacaoSoSePendente() {
        Cobranca pendente = novaCobranca();
        pendente.registrarTransacao("TX-1");
        pendente.liberarParaNovaTentativa();
        assertThat(pendente.getIdTransacao()).isNull();

        Cobranca paga = novaCobranca();
        paga.registrarTransacao("TX-2");
        paga.confirmarPagamento(LocalDate.of(2026, 11, 20));
        paga.liberarParaNovaTentativa();
        assertThat(paga.getIdTransacao()).isEqualTo("TX-2");
    }
}
