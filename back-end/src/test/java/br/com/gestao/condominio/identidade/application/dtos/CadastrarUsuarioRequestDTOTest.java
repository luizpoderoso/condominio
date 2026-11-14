package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** feat: manter usuários - validação do corpo da requisição de cadastro. */
class CadastrarUsuarioRequestDTOTest {

    private static final String NOME = "Maria da Silva";
    private static final String EMAIL = "maria@email.com";
    private static final String CPF = "12345678909";
    private static final LocalDate NASCIMENTO = LocalDate.of(1990, 5, 20);
    private static final String SENHA = "senhaForte123";

    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<CadastrarUsuarioRequestDTO>> validar(
            String nome, String email, String cpf, LocalDate nascimento, String senha) {
        return validator.validate(new CadastrarUsuarioRequestDTO(nome, email, cpf, nascimento, senha));
    }

    @Test
    void requisicaoCompletaEhValida() {
        assertThat(validar(NOME, EMAIL, CPF, NASCIMENTO, SENHA)).isEmpty();
    }

    // ---------- Nome completo ----------

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeNomeCompleto(String vazio) {
        assertThat(validar(vazio, EMAIL, CPF, NASCIMENTO, SENHA)).isNotEmpty();
    }

    @Test
    void nomeAceitaAte120CaracteresERecusaMais() {
        assertThat(validar("a".repeat(120), EMAIL, CPF, NASCIMENTO, SENHA)).isEmpty();
        assertThat(validar("a".repeat(121), EMAIL, CPF, NASCIMENTO, SENHA)).hasSize(1);
    }

    // ---------- E-mail ----------

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeEmail(String vazio) {
        assertThat(validar(NOME, vazio, CPF, NASCIMENTO, SENHA)).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"maria", "maria@", "@email.com", "maria email.com"})
    void recusaEmailInvalido(String email) {
        assertThat(validar(NOME, email, CPF, NASCIMENTO, SENHA)).hasSize(1);
    }

    // ---------- CPF ----------

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeCpf(String vazio) {
        assertThat(validar(NOME, EMAIL, vazio, NASCIMENTO, SENHA)).isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567890", "123456789012"})
    void cpfDevePossuirExatamente11Caracteres(String cpf) {
        assertThat(validar(NOME, EMAIL, cpf, NASCIMENTO, SENHA))
                .extracting(ConstraintViolation::getMessage)
                .contains("O CPF deve possuir exatamente 11 caracteres.");
    }

    // ---------- Data de nascimento ----------

    @Test
    void exigeDataDeNascimento() {
        assertThat(validar(NOME, EMAIL, CPF, null, SENHA)).hasSize(1);
    }

    @Test
    void dataDeNascimentoDeveEstarNoPassado() {
        assertThat(validar(NOME, EMAIL, CPF, LocalDate.now(), SENHA)).hasSize(1);
        assertThat(validar(NOME, EMAIL, CPF, LocalDate.now().plusDays(1), SENHA)).hasSize(1);
        assertThat(validar(NOME, EMAIL, CPF, LocalDate.now().minusDays(1), SENHA)).isEmpty();
    }

    // ---------- Senha ----------

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void exigeSenha(String vazio) {
        assertThat(validar(NOME, EMAIL, CPF, NASCIMENTO, vazio)).isNotEmpty();
    }

    @Test
    void senhaDevePossuirNoMinimo8Caracteres() {
        assertThat(validar(NOME, EMAIL, CPF, NASCIMENTO, "a".repeat(7))).hasSize(1);
        assertThat(validar(NOME, EMAIL, CPF, NASCIMENTO, "a".repeat(8))).isEmpty();
    }
}
