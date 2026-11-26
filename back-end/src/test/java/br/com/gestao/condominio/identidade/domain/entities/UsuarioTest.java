package br.com.gestao.condominio.identidade.domain.entities;

import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras da entidade Usuario sobre maioridade, edição e redefinição de senha. */
class UsuarioTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 12);

    private Usuario ativo() {
        return new Usuario("Maria Souza", "maria@email.com", "12345678909", LocalDate.of(1990, 5, 20), "hash-antigo", HOJE);
    }

    @Test
    void maioridadeEConferidaNaDataInformada() {
        LocalDate faz18Amanha = HOJE.minusYears(18).plusDays(1);
        Usuario usuario = ativo();

        assertThatThrownBy(() -> usuario.setDataNascimento(faz18Amanha, HOJE)).isInstanceOf(RegraDeNegocioException.class);

        usuario.setDataNascimento(faz18Amanha, HOJE.plusDays(1));
        assertThat(usuario.getDataNascimento()).isEqualTo(faz18Amanha);
    }

    @Test
    void nascidoEm29DeFevereiroCompleta18AnosEm1DeMarcoNoCadastroEEdicao() {
        LocalDate nascimento = LocalDate.of(2008, 2, 29);
        Usuario usuario = ativo();

        assertThatThrownBy(() -> usuario.setDataNascimento(nascimento, LocalDate.of(2026, 2, 28)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O usuário deve ter pelo menos 18 anos.");
        assertThatThrownBy(() -> new Usuario("Ana", "ana@email.com", "52998224725", nascimento, "hash", LocalDate.of(2026, 2, 28)))
                .isInstanceOf(RegraDeNegocioException.class);

        usuario.setDataNascimento(nascimento, LocalDate.of(2026, 3, 1));
        assertThat(usuario.getDataNascimento()).isEqualTo(nascimento);
        assertThat(new Usuario("Ana", "ana@email.com", "52998224725", nascimento, "hash", LocalDate.of(2026, 3, 1)).getDataNascimento())
                .isEqualTo(nascimento);
    }

    @Test
    void nascidoEm29DeFevereiroCompleta18AnosEm1DeMarcoNoMinhaConta() {
        LocalDate nascimento = LocalDate.of(2008, 2, 29);
        Usuario usuario = ativo();

        assertThatThrownBy(() -> usuario.atualizarDadosCadastrais(null, null, nascimento, LocalDate.of(2026, 2, 28)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("O usuário deve ter pelo menos 18 anos.");

        usuario.atualizarDadosCadastrais(null, null, nascimento, LocalDate.of(2026, 3, 1));
        assertThat(usuario.getDataNascimento()).isEqualTo(nascimento);
    }

    @Test
    void nascidosNosDiasVizinhosCompletam18AnosNoProprioDia() {
        Usuario usuario = ativo();

        usuario.setDataNascimento(LocalDate.of(2008, 2, 28), LocalDate.of(2026, 2, 28));
        assertThatThrownBy(() -> usuario.setDataNascimento(LocalDate.of(2008, 3, 1), LocalDate.of(2026, 2, 28)))
                .isInstanceOf(RegraDeNegocioException.class);
        usuario.setDataNascimento(LocalDate.of(2008, 3, 1), LocalDate.of(2026, 3, 1));
    }

    @Test
    void naoExisteSetterDeNascimentoSemValidacaoDeMaioridade() {
        assertThat(Usuario.class.getMethods())
                .noneMatch(metodo -> metodo.getName().equals("setDataNascimento") && metodo.getParameterCount() == 1);
    }

    private Usuario inativo() {
        Usuario usuario = ativo();
        usuario.inativar(false); // sem pendências nem vínculos
        return usuario;
    }

    /** Morador com o papel de Morador (com id, como se já estivesse gravado). */
    private PapelUsuario tornarMorador(Usuario usuario) {
        usuario.adicionarPapel(Papel.MORADOR);
        PapelUsuario papel = usuario.getPapeis().getFirst();
        papel.setId(UUID.randomUUID());
        return papel;
    }

    @Test
    void naoRemoveOPapelDeMoradorDeQuemTemVinculo() {
        Usuario usuario = ativo();
        PapelUsuario morador = tornarMorador(usuario);
        usuario.adicionarVinculo(UUID.randomUUID());

        assertThatThrownBy(() -> usuario.removerPapel(morador.getId()))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("Remova o vínculo antes de desvincular o papel de Morador");
        assertThat(usuario.getPapeis()).containsExactly(morador);
    }

    @Test
    void removeOPapelDeMoradorDeQuemNaoTemVinculo() {
        Usuario usuario = ativo();
        PapelUsuario morador = tornarMorador(usuario);

        usuario.removerPapel(morador.getId());

        assertThat(usuario.getPapeis()).isEmpty();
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
    void naoAtualizaDadosCadastraisDeUsuarioInativo() {
        Usuario usuario = inativo();

        assertThatThrownBy(() -> usuario.atualizarDadosCadastrais("Outro Nome", "52998224725", LocalDate.of(1985, 1, 1), HOJE))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível editar dados cadastrais de um usuário inativo.");
        assertThat(usuario.getNomeCompleto()).isEqualTo("Usuário Anonimizado");
        assertThat(usuario.getCpf()).isEqualTo("00000000000");
        assertThat(usuario.getDataNascimento()).isEqualTo(LocalDate.MIN);
    }

    @Test
    void naoAtualizaCredenciaisDeUsuarioInativo() {
        Usuario usuario = inativo();

        assertThatThrownBy(() -> usuario.atualizarCredenciais("novo@email.com", "hash-novo"))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível editar dados cadastrais de um usuário inativo.");
        assertThat(usuario.getEmail()).isEqualTo("anonimo@cond.com.br");
        assertThat(usuario.getSenha()).isEqualTo("hash-antigo");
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
