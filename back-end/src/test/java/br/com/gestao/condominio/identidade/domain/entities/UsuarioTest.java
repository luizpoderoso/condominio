package br.com.gestao.condominio.identidade.domain.entities;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/** Regras da entidade Usuario sobre edição e redefinição de senha. */
class UsuarioTest {

    private Usuario ativo() {
        return new Usuario("Maria Souza", "maria@email.com", "12345678909", LocalDate.of(1990, 5, 20), "hash-antigo");
    }

    private Usuario inativo() {
        Usuario usuario = ativo();
        usuario.setStatus(StatusUsuario.INATIVO, mock(IFinancasIntegrationService.class)); // sem pendências nem vínculos
        return usuario;
    }

    @Test
    void usuarioAtivoPodeSerEditado() {
        ativo().garantirQuePodeSerEditado(); // não lança
    }

    @Test
    void usuarioInativoNaoPodeSerEditado() {
        assertThatThrownBy(inativo()::garantirQuePodeSerEditado)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível editar dados cadastrais de um usuário inativo.");
    }

    @Test
    void redefinirSenhaTrocaASenhaDoUsuarioAtivo() {
        Usuario usuario = ativo();

        usuario.redefinirSenha("hash-novo");

        assertThat(usuario.getSenha()).isEqualTo("hash-novo");
    }

    @Test
    void usuarioInativoNaoPodeTerASenhaRedefinida() {
        assertThatThrownBy(inativo()::garantirQueSenhaPodeSerRedefinida)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível redefinir a senha de um usuário inativo");
    }

    @Test
    void naoRedefineASenhaDeUsuarioInativo() {
        Usuario usuario = inativo();

        assertThatThrownBy(() -> usuario.redefinirSenha("hash-novo"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível redefinir a senha de um usuário inativo");
        assertThat(usuario.getSenha()).isEqualTo("hash-antigo");
    }
}
