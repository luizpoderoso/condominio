package br.com.gestao.condominio.financas.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Validação do corpo de POST e PUT /despesas (RF36, RF38). */
class DespesaRequestDTOTest {

    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<DespesaRequestDTO>> validar(String detalhes, BigDecimal valor, YearMonth mes) {
        return validator.validate(new DespesaRequestDTO(detalhes, valor, mes));
    }

    @Test
    void requisicaoCompletaEhValida() {
        assertThat(validar("Conta de energia", new BigDecimal("1500.00"), MES)).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeDetalhesNaoVazios(String vazio) {
        assertThat(validar(vazio, new BigDecimal("10.00"), MES)).isNotEmpty();
    }

    @Test
    void detalhesAceitamAte255CaracteresERecusamMais() {
        assertThat(validar("a".repeat(255), new BigDecimal("10.00"), MES)).isEmpty();
        assertThat(validar("a".repeat(256), new BigDecimal("10.00"), MES)).hasSize(1);
    }

    @Test
    void valorPrecisaSerMaiorQueZero() {
        assertThat(validar("Conta", null, MES)).hasSize(1);
        assertThat(validar("Conta", BigDecimal.ZERO, MES)).hasSize(1);
        assertThat(validar("Conta", new BigDecimal("-5.00"), MES)).hasSize(1);
        assertThat(validar("Conta", new BigDecimal("0.01"), MES)).isEmpty();
    }

    @Test
    void exigeMesDeReferencia() {
        assertThat(validar("Conta", new BigDecimal("10.00"), null)).hasSize(1);
    }
}
