package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** Atualizar Dados Cadastrais: validação do corpo da requisição. Campos ausentes (null) mantêm o valor atual. */
class AtualizarDadosCadastraisRequestDTOTest {

    private static final String SENHA_ATUAL = "senhaAtual123";

    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<AtualizarDadosCadastraisRequestDTO>> validar(String cpf, String email) {
        return validator.validate(new AtualizarDadosCadastraisRequestDTO(null, cpf, null, email, null, SENHA_ATUAL));
    }

    private static Set<String> mensagens(Set<? extends ConstraintViolation<?>> violacoes) {
        return violacoes.stream().map(ConstraintViolation::getMessage).collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void semCamposParaAlterarEhValida() {
        assertThat(validar(null, null)).isEmpty();
    }

    // ---------- E-mail ----------

    @Test
    void aceitaEmailValido() {
        assertThat(validar(null, "maria@email.com")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void recusaEmailVazio(String vazio) {
        assertThat(mensagens(validar(null, vazio))).contains("E-mail inválido.");
    }

    @Test
    void recusaEmailMalFormado() {
        assertThat(mensagens(validar(null, "maria.email.com"))).contains("Formato de email inválido.");
    }

    // ---------- Nova senha ----------

    private Set<ConstraintViolation<AtualizarDadosCadastraisRequestDTO>> validarNovaSenha(String novaSenha) {
        return validator.validate(new AtualizarDadosCadastraisRequestDTO(null, null, null, null, novaSenha, SENHA_ATUAL));
    }

    @Test
    void novaSenhaExigeNoMinimo8Caracteres() {
        assertThat(mensagens(validarNovaSenha("a".repeat(7)))).containsExactly("A senha deve ter no mínimo 8 caracteres.");
        assertThat(validarNovaSenha("a".repeat(8))).isEmpty();
    }

    // ---------- CPF ----------

    @ParameterizedTest
    @ValueSource(strings = {"12345678909", "123.456.789-09"})
    void aceitaCpfValidoComOuSemMascara(String cpf) {
        assertThat(validar(cpf, null)).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "1234567890", "12345678900"})
    void recusaCpfInvalido(String cpf) {
        assertThat(mensagens(validar(cpf, null))).contains("Cpf incorreto.");
    }
}
