package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Iniciar Sessão: validação das credenciais enviadas na etapa 1 do login. */
class IniciarSessaoRequestDTOTest {

    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void senhaExigeNoMinimo8Caracteres() {
        assertThat(validator.validate(new IniciarSessaoRequestDTO("maria@email.com", "a".repeat(7))))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("A senha deve ter no mínimo 8 caracteres");
        assertThat(validator.validate(new IniciarSessaoRequestDTO("maria@email.com", "a".repeat(8)))).isEmpty();
    }
}
