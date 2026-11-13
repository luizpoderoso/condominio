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
    private IFinancasIntegrationService financasIntegrationService;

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

        // Prepara um usuário padrão para os testes
        usuario = new Usuario();
        usuario.setId(usuarioId);
        usuario.setStatus(StatusUsuario.ATIVO);
    }

    @Test
    @DisplayName("Deve inativar a conta com sucesso quando todas as validações passarem")
    void deveInativarContaComSucesso() {
        // Arrange
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(false);

        // Act
        controller.inativarConta();

        // Assert
        assertEquals(StatusUsuario.INATIVO, usuario.getStatus());

        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(usuarioId), any(Instant.class));
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir no banco")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        // Arrange
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(RecursoNaoEncontradoException.class, () -> controller.inativarConta());

        // Garante que não executou as ações seguintes
        verifyNoInteractions(financasIntegrationService, sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o usuário já estiver inativo")
    void deveLancarExcecaoQuandoUsuarioJaEstiverInativo() {
        // Arrange
        usuario.setStatus(StatusUsuario.INATIVO);

        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));

        // Act & Assert
        assertThrows(ConflitoException.class, () -> controller.inativarConta());

        verifyNoInteractions(financasIntegrationService, sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário possuir pendências financeiras")
    void deveLancarExcecaoQuandoUsuarioTiverPendenciasFinanceiras() {
        // Arrange
        when(usuarioContext.obterUsuarioLogado()).thenReturn(usuarioAutenticado);
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario)).thenReturn(true); // Retorna true para pendências

        // Act & Assert
        assertThrows(RegraDeNegocioException.class, () -> controller.inativarConta());

        verifyNoInteractions(sessaoRepository);
        verify(usuarioRepository, never()).save(any());
    }
}