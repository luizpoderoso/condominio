package br.com.gestao.condominio.financas.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PagarCobrancaManualRequestDTOTest {

    private static ValidatorFactory fabrica;
    private static Validator validador;

    @BeforeAll
    static void abrirValidador() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validador = fabrica.getValidator();
    }

    @AfterAll
    static void fecharValidador() {
        fabrica.close();
    }

    @Test
    void aDataDePagamentoEObrigatoria() {
        Set<ConstraintViolation<PagarCobrancaManualRequestDTO>> violacoes =
                validador.validate(new PagarCobrancaManualRequestDTO(null));

        assertThat(violacoes).hasSize(1);
        assertThat(violacoes.iterator().next().getPropertyPath()).hasToString("dataPagamento");
    }

    @Test
    void comADataInformadaNaoHaViolacoes() {
        assertThat(validador.validate(new PagarCobrancaManualRequestDTO(LocalDate.of(2026, 11, 10)))).isEmpty();
    }
}
