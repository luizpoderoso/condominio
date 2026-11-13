package br.com.gestao.condominio.comunicacao.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** feat: adicionar fluxo de emissão de chamado — validação do corpo da requisição. */
class ChamadoRequestDTOTest {

    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<ChamadoRequestDTO>> validar(UUID unidade, String titulo, String descricao) {
        return validator.validate(new ChamadoRequestDTO(unidade, titulo, descricao));
    }

    @Test
    void requisicaoCompletaEhValida() {
        assertThat(validar(UUID.randomUUID(), "Vazamento", "Pingando")).isEmpty();
    }

    @Test
    void exigeUnidade() {
        assertThat(validar(null, "Vazamento", "Pingando")).hasSize(1);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeTituloEDescricaoNaoVazios(String vazio) {
        assertThat(validar(UUID.randomUUID(), vazio, "Pingando")).isNotEmpty();
        assertThat(validar(UUID.randomUUID(), "Vazamento", vazio)).isNotEmpty();
    }

    @Test
    void tituloAceitaAte100CaracteresERecusaMais() {
        assertThat(validar(UUID.randomUUID(), "a".repeat(100), "Pingando")).isEmpty();
        assertThat(validar(UUID.randomUUID(), "a".repeat(101), "Pingando")).hasSize(1);
    }
}
