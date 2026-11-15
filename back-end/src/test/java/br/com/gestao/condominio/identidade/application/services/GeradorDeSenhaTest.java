package br.com.gestao.condominio.identidade.application.services;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** feat: redefinir senha do usuário - geração da senha aleatória */
class GeradorDeSenhaTest {

    private static final int REPETICOES = 2_000;

    private final GeradorDeSenha gerador = new GeradorDeSenha();

    @Test
    @DisplayName("Deve gerar senhas com 8 ou mais caracteres, como exige o Dicionário de Dados")
    void deveGerarSenhaComTamanhoMinimo() {
        for (int i = 0; i < REPETICOES; i++)
            assertThat(gerador.gerar()).hasSizeGreaterThanOrEqualTo(8).hasSize(GeradorDeSenha.TAMANHO);
    }

    @Test
    @DisplayName("Deve gerar apenas caracteres alfanuméricos")
    void deveGerarApenasAlfanumericos() {
        for (int i = 0; i < REPETICOES; i++)
            assertThat(gerador.gerar()).matches("[A-Za-z0-9]+");
    }

    @Test
    @DisplayName("Deve gerar sempre pelo menos uma letra e um dígito")
    void deveGerarLetraEDigito() {
        for (int i = 0; i < REPETICOES; i++) {
            String senha = gerador.gerar();
            assertThat(senha).containsPattern("[A-Za-z]").containsPattern("[0-9]");
        }
    }

    @Test
    @DisplayName("Não deve gerar caracteres ambíguos (0, O, 1, I, l)")
    void naoDeveGerarCaracteresAmbiguos() {
        for (int i = 0; i < REPETICOES; i++)
            assertThat(gerador.gerar()).doesNotContainPattern("[0O1Il]");
    }

    @Test
    @DisplayName("Deve gerar senhas diferentes a cada chamada")
    void deveGerarSenhasDiferentes() {
        Set<String> senhas = new HashSet<>();
        for (int i = 0; i < REPETICOES; i++)
            senhas.add(gerador.gerar());

        assertThat(senhas).hasSize(REPETICOES);
    }
}
