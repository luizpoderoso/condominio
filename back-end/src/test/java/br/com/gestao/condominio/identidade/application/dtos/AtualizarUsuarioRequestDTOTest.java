package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** feat: manter usuários - validação do corpo da requisição de atualização. */
class AtualizarUsuarioRequestDTOTest {

    private static final String NOME = "Maria da Silva";
    private static final String EMAIL = "maria@email.com";
    private static final String CPF = "12345678909";
    private static final LocalDate NASCIMENTO = LocalDate.of(1990, 5, 20);

    private static Validator validator;

    @BeforeAll
    static void criarValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Set<ConstraintViolation<AtualizarUsuarioRequestDTO>> validar(
            String nome, String email, String cpf, LocalDate nascimento) {
        return validator.validate(new AtualizarUsuarioRequestDTO(
                Optional.ofNullable(nome), Optional.ofNullable(email),
                Optional.ofNullable(cpf), Optional.ofNullable(nascimento)));
    }

    @Test
    void requisicaoCompletaEhValida() {
        assertThat(validar(NOME, EMAIL, CPF, NASCIMENTO)).isEmpty();
    }

    @Test
    void camposAusentesSaoAceitos() {
        // A exigência de ao menos um campo é responsabilidade do controller
        assertThat(validar(null, null, null, null)).isEmpty();
        assertThat(validar(NOME, null, null, null)).isEmpty();
        assertThat(validar(null, EMAIL, null, null)).isEmpty();
        assertThat(validar(null, null, CPF, null)).isEmpty();
        assertThat(validar(null, null, null, NASCIMENTO)).isEmpty();
    }

    // ---------- Nome completo ----------

    @Test
    void nomeAceitaAte120CaracteresERecusaMais() {
        assertThat(validar("a".repeat(120), null, null, null)).isEmpty();
        assertThat(validar("a".repeat(121), null, null, null)).hasSize(1);
    }

    // ---------- E-mail ----------

    @ParameterizedTest
    @ValueSource(strings = {"maria", "maria@", "@email.com", "maria email.com"})
    void recusaEmailInvalido(String email) {
        assertThat(validar(null, email, null, null)).hasSize(1);
    }

    // ---------- CPF ----------

    @ParameterizedTest
    @ValueSource(strings = {"1234567890", "123456789012"})
    void cpfDevePossuirExatamente11Caracteres(String cpf) {
        assertThat(validar(null, null, cpf, null))
                .extracting(ConstraintViolation::getMessage)
                .contains("O CPF deve possuir exatamente 11 caracteres.");
    }

    @Test
    void recusaCpfComPontuacao() {
        // O @CPF aceita o formato com pontuação, mas o @Size exige somente os 11 dígitos
        assertThat(validar(null, null, "123.456.789-09", null))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("O CPF deve possuir exatamente 11 caracteres.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345678900", "11111111111"})
    void recusaCpfComDigitosVerificadoresInvalidos(String cpf) {
        assertThat(validar(null, null, cpf, null))
                .extracting(ConstraintViolation::getMessage)
                .containsExactly("O CPF é inválido.");
    }

    // ---------- Data de nascimento ----------

    @Test
    void dataDeNascimentoDeveEstarNoPassado() {
        assertThat(validar(null, null, null, LocalDate.now())).hasSize(1);
        assertThat(validar(null, null, null, LocalDate.now().plusDays(1))).hasSize(1);
        assertThat(validar(null, null, null, LocalDate.now().minusDays(1))).isEmpty();
    }
}
