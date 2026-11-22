package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Manter usuários: inativação de usuário pelo administrador (DELETE /usuarios/{id}) */
@ExtendWith(MockitoExtension.class)
class ManterUsuariosControllerInativacaoTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    private static final UUID ID_ALVO = UUID.randomUUID();
    private static final UUID ID_ADMIN = UUID.randomUUID();

    @Mock UsuarioContext usuarioContext;
    @Mock UsuarioRepository usuarioRepository;
    @Mock SessaoRepository sessaoRepository;
    @Mock IFinancasIntegrationService financasIntegrationService;
    @Mock PasswordEncoder encoder;

    ManterUsuariosController controller;
    Usuario usuarioAlvo;

    @BeforeEach
    void preparar() {
        controller = new ManterUsuariosController(usuarioContext, usuarioRepository, sessaoRepository,
                financasIntegrationService, encoder, RELOGIO);

        usuarioAlvo = new Usuario("Maria da Silva", "maria@email.com", "12345678909",
                LocalDate.of(1990, 5, 20), "hash", LocalDate.now(RELOGIO));
        usuarioAlvo.setId(ID_ALVO);

        lenient().when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(ID_ADMIN, Papel.ADMINISTRADOR));
    }

    private void usuarioAlvoExiste() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.of(usuarioAlvo));
    }

    private void assertNadaFoiAlterado() {
        verify(sessaoRepository, never()).revogarSessoesAtivasDoUsuario(any(), any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve inativar o usuário, revogar as sessões e salvar")
    void deveInativarUsuarioComSucesso() {
        usuarioAlvoExiste();
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuarioAlvo)).thenReturn(false);

        controller.inativarUsuario(ID_ALVO);

        assertThat(usuarioAlvo.getStatus()).isEqualTo(StatusUsuario.INATIVO);

        InOrder ordem = inOrder(sessaoRepository, usuarioRepository);
        ordem.verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(ID_ALVO), any(Instant.class));
        ordem.verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve anonimizar os dados pessoais do usuário inativado")
    void deveAnonimizarDadosDoUsuario() {
        usuarioAlvoExiste();
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuarioAlvo)).thenReturn(false);

        controller.inativarUsuario(ID_ALVO);

        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo("Usuário Anonimizado");
        assertThat(usuarioAlvo.getEmail()).isEqualTo("anonimo@cond.com.br");
        assertThat(usuarioAlvo.getCpf()).isEqualTo("00000000000");
        assertThat(usuarioAlvo.getDataNascimento()).isEqualTo(LocalDate.MIN);
    }

    @Test
    @DisplayName("Deve revogar as sessões com um instante próximo do momento da inativação")
    void deveRevogarSessoesNoMomentoDaInativacao() {
        usuarioAlvoExiste();
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuarioAlvo)).thenReturn(false);

        Instant antes = Instant.now();
        controller.inativarUsuario(ID_ALVO);
        Instant depois = Instant.now();

        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(ID_ALVO),
                argThat(instante -> !instante.isBefore(antes) && !instante.isAfter(depois)));
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verifyNoInteractions(usuarioContext, financasIntegrationService);
        assertNadaFoiAlterado();
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o administrador tentar inativar a própria conta")
    void deveLancarExcecaoQuandoAdminTentarSeInativar() {
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(ID_ALVO, Papel.ADMINISTRADOR));
        usuarioAlvoExiste();

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuarioAlvo.getStatus()).isEqualTo(StatusUsuario.ATIVO);
        verifyNoInteractions(financasIntegrationService);
        assertNadaFoiAlterado();
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o usuário já estiver inativo, sem consultar finanças")
    void deveLancarExcecaoQuandoUsuarioJaInativo() {
        usuarioAlvo.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);
        usuarioAlvoExiste();

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(ConflitoException.class);

        verifyNoInteractions(financasIntegrationService);
        assertNadaFoiAlterado();
    }

    @Test
    @DisplayName("Usuário já inativo com pendências deve receber ConflitoException, não RegraDeNegocioException")
    void usuarioInativoComPendenciasRecebeConflito() {
        usuarioAlvo.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);
        usuarioAlvoExiste();
        lenient().when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuarioAlvo)).thenReturn(true);

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(ConflitoException.class);
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário possuir pendências financeiras")
    void deveLancarExcecaoQuandoUsuarioPossuirPendencias() {
        usuarioAlvoExiste();
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuarioAlvo)).thenReturn(true);

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuarioAlvo.getStatus()).isEqualTo(StatusUsuario.ATIVO);
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo("Maria da Silva");
        assertNadaFoiAlterado();
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário possuir vínculo a uma unidade habitacional")
    void deveLancarExcecaoQuandoUsuarioPossuirVinculo() {
        usuarioAlvo.adicionarPapel(Papel.MORADOR);
        usuarioAlvo.adicionarVinculo(UUID.randomUUID());
        usuarioAlvoExiste();

        assertThatThrownBy(() -> controller.inativarUsuario(ID_ALVO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("vínculo");

        assertThat(usuarioAlvo.getStatus()).isEqualTo(StatusUsuario.ATIVO);
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo("Maria da Silva");
        assertThat(usuarioAlvo.getEmail()).isEqualTo("maria@email.com");
        assertThat(usuarioAlvo.getCpf()).isEqualTo("12345678909");
        // O vínculo é checado antes das finanças
        verifyNoInteractions(financasIntegrationService);
        assertNadaFoiAlterado();
    }
}
