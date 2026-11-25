package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.FinancasIntegrationService;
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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InativarPropriaContaControllerTest {

    @Mock
    private SessaoRepository sessaoRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioContext usuarioContext;

    @Mock
    private FinancasIntegrationService financasIntegrationService;

    @InjectMocks
    private InativarPropriaContaController controller;

    private UUID usuarioId;
    private Usuario usuario;
    private UsuarioAutenticado usuarioAutenticado;

    @BeforeEach
    void setUp() {
        usuarioId = UUID.randomUUID();

        // Simula o retorno do contexto de segurança
        usuarioAutenticado = new UsuarioAutenticado(usuarioId, Papel.MORADOR);

        // Prepara um usuário padrão para os testes (já nasce ATIVO)
        usuario = new Usuario();
        usuario.setId(usuarioId);
    }

    @Test
    @DisplayName("Deve inativar a conta com sucesso quando todas as validações passarem")
    void deveInativarContaComSucesso() {
        // Preparação
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(false);

        // Execução
        controller.inativarConta();

        // Verificação
        assertEquals(StatusUsuario.INATIVO, usuario.getStatus());

        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(usuarioId), any(Instant.class));
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir no banco")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        // Preparação
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.empty());

        // Execução e verificação
        assertThrows(RecursoNaoEncontradoException.class, () -> controller.inativarConta());

        // Garante que não executou as ações seguintes
        verifyNoInteractions(financasIntegrationService, sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o usuário já estiver inativo")
    void deveLancarExcecaoQuandoUsuarioJaEstiverInativo() {
        // Preparação
        usuario.inativar(false);

        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));

        // Execução e verificação
        assertThrows(ConflitoException.class, () -> controller.inativarConta());

        verifyNoInteractions(sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário possuir pendências financeiras")
    void deveLancarExcecaoQuandoUsuarioTiverPendenciasFinanceiras() {
        // Preparação
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(true); // Retorna true para pendências

        // Execução e verificação
        assertThrows(RegraDeNegocioException.class, () -> controller.inativarConta());

        verifyNoInteractions(sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário possuir vínculo a uma unidade habitacional")
    void deveLancarExcecaoQuandoUsuarioPossuirVinculo() {
        // Preparação
        usuario.adicionarPapel(Papel.MORADOR);
        usuario.adicionarVinculo(UUID.randomUUID());

        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(true);

        // Execução e verificação
        RegraDeNegocioException excecao = assertThrows(RegraDeNegocioException.class, () -> controller.inativarConta());
        assertTrue(excecao.getMessage().contains("vínculo"));

        // O vínculo é checado antes das finanças, e as sessões não são revogadas
        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        verifyNoInteractions(sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o único administrador ativo tentar inativar a própria conta")
    void deveLancarExcecaoQuandoUnicoAdministradorAtivo() {
        // Preparação
        usuario.adicionarPapel(Papel.ADMINISTRADOR);

        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.countByPapeisPapelAndStatus(Papel.ADMINISTRADOR, StatusUsuario.ATIVO)).thenReturn(1);

        // Execução e verificação
        RegraDeNegocioException excecao = assertThrows(RegraDeNegocioException.class, () -> controller.inativarConta());
        assertTrue(excecao.getMessage().contains("administrador"));

        assertEquals(StatusUsuario.ATIVO, usuario.getStatus());
        verifyNoInteractions(financasIntegrationService, sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve inativar a conta do administrador quando houver outro administrador ativo")
    void deveInativarAdministradorQuandoHouverOutroAtivo() {
        // Preparação
        usuario.adicionarPapel(Papel.ADMINISTRADOR);

        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.countByPapeisPapelAndStatus(Papel.ADMINISTRADOR, StatusUsuario.ATIVO)).thenReturn(2);
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(false);

        // Execução
        controller.inativarConta();

        // Verificação
        assertEquals(StatusUsuario.INATIVO, usuario.getStatus());
        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(usuarioId), any(Instant.class));
        verify(usuarioRepository).save(usuario);
    }
}