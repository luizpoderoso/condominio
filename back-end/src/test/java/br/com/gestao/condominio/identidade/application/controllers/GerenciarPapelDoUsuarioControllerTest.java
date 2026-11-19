package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AdicionarPapelDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GerenciarPapelDoUsuarioControllerTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private UsuarioContext usuarioContext;

    @InjectMocks
    private GerenciarPapelDoUsuarioController controller;

    private UUID idUsuarioAlvo;
    private Usuario usuarioAlvo;

    @BeforeEach
    void setUp() {
        idUsuarioAlvo = UUID.randomUUID();

        usuarioAlvo = new Usuario();
        usuarioAlvo.setId(idUsuarioAlvo);
    }

    private void logarComo(Papel papel) {
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), papel));
    }

    private boolean usuarioAlvoPossui(Papel papel) {
        return usuarioAlvo.getPapeis().stream().anyMatch(papelUsuario -> papelUsuario.getPapel() == papel);
    }

    private void assertProibido(AdicionarPapelDTO dto) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.adicionarPapel(dto));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());

        verifyNoInteractions(usuarioRepository);
        assertTrue(usuarioAlvo.getPapeis().isEmpty());
    }

    // ---------- Porteiro ----------

    @Test
    @DisplayName("Porteiro deve conseguir adicionar papel de Morador")
    void porteiroDeveAdicionarPapelMorador() {
        logarComo(Papel.PORTEIRO);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.of(usuarioAlvo));

        controller.adicionarPapel(new AdicionarPapelDTO(idUsuarioAlvo, Papel.MORADOR));

        assertTrue(usuarioAlvoPossui(Papel.MORADOR));
        assertEquals(1, usuarioAlvo.getPapeis().size());
    }

    @ParameterizedTest(name = "Porteiro não pode adicionar papel {0}")
    @EnumSource(value = Papel.class, names = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    @DisplayName("Porteiro não deve adicionar papéis diferentes de Morador")
    void porteiroNaoDeveAdicionarOutrosPapeis(Papel papel) {
        logarComo(Papel.PORTEIRO);

        assertProibido(new AdicionarPapelDTO(idUsuarioAlvo, papel));
    }

    // ---------- Síndico ----------

    @ParameterizedTest(name = "Síndico pode adicionar papel {0}")
    @EnumSource(value = Papel.class, names = {"MORADOR", "PORTEIRO"})
    @DisplayName("Síndico deve conseguir adicionar papéis de Morador e Porteiro")
    void sindicoDeveAdicionarPapeisPermitidos(Papel papel) {
        logarComo(Papel.SINDICO);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.of(usuarioAlvo));

        controller.adicionarPapel(new AdicionarPapelDTO(idUsuarioAlvo, papel));

        assertTrue(usuarioAlvoPossui(papel));
    }

    @ParameterizedTest(name = "Síndico não pode adicionar papel {0}")
    @EnumSource(value = Papel.class, names = {"SINDICO", "ADMINISTRADOR"})
    @DisplayName("Síndico não deve adicionar papéis de Síndico ou Administrador")
    void sindicoNaoDeveAdicionarPapeisRestritos(Papel papel) {
        logarComo(Papel.SINDICO);

        assertProibido(new AdicionarPapelDTO(idUsuarioAlvo, papel));
    }

    // ---------- Administrador ----------

    @ParameterizedTest(name = "Administrador pode adicionar papel {0}")
    @EnumSource(Papel.class)
    @DisplayName("Administrador deve conseguir adicionar qualquer papel")
    void administradorDeveAdicionarQualquerPapel(Papel papel) {
        logarComo(Papel.ADMINISTRADOR);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.of(usuarioAlvo));

        controller.adicionarPapel(new AdicionarPapelDTO(idUsuarioAlvo, papel));

        assertTrue(usuarioAlvoPossui(papel));
    }

    // ---------- Morador ----------

    @ParameterizedTest(name = "Morador não pode adicionar papel {0}")
    @EnumSource(Papel.class)
    @DisplayName("Morador não deve adicionar nenhum papel")
    void moradorNaoDeveAdicionarPapel(Papel papel) {
        logarComo(Papel.MORADOR);

        assertProibido(new AdicionarPapelDTO(idUsuarioAlvo, papel));
    }

    // ---------- Regras do usuário alvo ----------

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário alvo não existir")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        logarComo(Papel.ADMINISTRADOR);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.empty());

        AdicionarPapelDTO dto = new AdicionarPapelDTO(idUsuarioAlvo, Papel.MORADOR);

        assertThrows(RecursoNaoEncontradoException.class, () -> controller.adicionarPapel(dto));
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o usuário já possuir o papel")
    void deveLancarExcecaoQuandoUsuarioJaPossuirPapel() {
        usuarioAlvo.getPapeis().add(new PapelUsuario(Papel.MORADOR));

        logarComo(Papel.SINDICO);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.of(usuarioAlvo));

        AdicionarPapelDTO dto = new AdicionarPapelDTO(idUsuarioAlvo, Papel.MORADOR);

        assertThrows(ConflitoException.class, () -> controller.adicionarPapel(dto));
        assertEquals(1, usuarioAlvo.getPapeis().size());
    }

    @Test
    @DisplayName("Deve manter os papéis existentes ao adicionar um novo papel")
    void deveManterPapeisExistentesAoAdicionarNovo() {
        usuarioAlvo.getPapeis().add(new PapelUsuario(Papel.MORADOR));

        logarComo(Papel.SINDICO);
        when(usuarioRepository.findById(idUsuarioAlvo)).thenReturn(Optional.of(usuarioAlvo));

        controller.adicionarPapel(new AdicionarPapelDTO(idUsuarioAlvo, Papel.PORTEIRO));

        assertEquals(2, usuarioAlvo.getPapeis().size());
        assertTrue(usuarioAlvoPossui(Papel.MORADOR));
        assertTrue(usuarioAlvoPossui(Papel.PORTEIRO));
    }

    // =====================================================================
    // Remoção de papel (DELETE /papeis/{idPapel})
    // =====================================================================

    /** Cria um papel já persistido (com id) e o vincula ao usuário alvo. */
    private PapelUsuario vincularPapel(Papel papel) {
        PapelUsuario papelUsuario = new PapelUsuario(papel);
        papelUsuario.setId(UUID.randomUUID());
        usuarioAlvo.getPapeis().add(papelUsuario);
        return papelUsuario;
    }

    // PapelUsuario não inclui campos no equals, então comparamos por id em vez de usar contains()
    private boolean usuarioAlvoPossuiPapelComId(UUID idPapel) {
        return usuarioAlvo.getPapeis().stream().anyMatch(papelUsuario -> idPapel.equals(papelUsuario.getId()));
    }

    private void prepararRemocao(Papel papelLogado, PapelUsuario papelAlvo) {
        logarComo(papelLogado);
        when(usuarioRepository.findByPapeisId(papelAlvo.getId())).thenReturn(Optional.of(usuarioAlvo));
    }

    private void assertRemovido(PapelUsuario papelAlvo) {
        controller.removerPapel(papelAlvo.getId());

        assertFalse(usuarioAlvoPossuiPapelComId(papelAlvo.getId()));
        verify(usuarioRepository).save(usuarioAlvo);
    }

    private void assertRemocaoProibida(PapelUsuario papelAlvo) {
        int quantidadeAntes = usuarioAlvo.getPapeis().size();

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.removerPapel(papelAlvo.getId()));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());

        assertTrue(usuarioAlvoPossuiPapelComId(papelAlvo.getId()));
        assertEquals(quantidadeAntes, usuarioAlvo.getPapeis().size());
        verify(usuarioRepository, never()).save(any());
    }

    // ---------- Porteiro ----------

    @Test
    @DisplayName("Porteiro deve conseguir remover papel de Morador")
    void porteiroDeveRemoverPapelMorador() {
        PapelUsuario papelAlvo = vincularPapel(Papel.MORADOR);
        prepararRemocao(Papel.PORTEIRO, papelAlvo);

        assertRemovido(papelAlvo);
    }

    @ParameterizedTest(name = "Porteiro não pode remover papel {0}")
    @EnumSource(value = Papel.class, names = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    @DisplayName("Porteiro não deve remover papéis diferentes de Morador")
    void porteiroNaoDeveRemoverOutrosPapeis(Papel papel) {
        PapelUsuario papelAlvo = vincularPapel(papel);
        prepararRemocao(Papel.PORTEIRO, papelAlvo);

        assertRemocaoProibida(papelAlvo);
    }

    // ---------- Síndico ----------

    @ParameterizedTest(name = "Síndico pode remover papel {0}")
    @EnumSource(value = Papel.class, names = {"MORADOR", "PORTEIRO"})
    @DisplayName("Síndico deve conseguir remover papéis de Morador e Porteiro")
    void sindicoDeveRemoverPapeisPermitidos(Papel papel) {
        PapelUsuario papelAlvo = vincularPapel(papel);
        prepararRemocao(Papel.SINDICO, papelAlvo);

        assertRemovido(papelAlvo);
    }

    @ParameterizedTest(name = "Síndico não pode remover papel {0}")
    @EnumSource(value = Papel.class, names = {"SINDICO", "ADMINISTRADOR"})
    @DisplayName("Síndico não deve remover papéis de Síndico ou Administrador")
    void sindicoNaoDeveRemoverPapeisRestritos(Papel papel) {
        PapelUsuario papelAlvo = vincularPapel(papel);
        prepararRemocao(Papel.SINDICO, papelAlvo);

        assertRemocaoProibida(papelAlvo);
    }

    // ---------- Administrador ----------

    @ParameterizedTest(name = "Administrador pode remover papel {0}")
    @EnumSource(Papel.class)
    @DisplayName("Administrador deve conseguir remover qualquer papel")
    void administradorDeveRemoverQualquerPapel(Papel papel) {
        PapelUsuario papelAlvo = vincularPapel(papel);
        prepararRemocao(Papel.ADMINISTRADOR, papelAlvo);

        assertRemovido(papelAlvo);
    }

    // ---------- Morador ----------

    @ParameterizedTest(name = "Morador não pode remover papel {0}")
    @EnumSource(Papel.class)
    @DisplayName("Morador não deve remover nenhum papel")
    void moradorNaoDeveRemoverPapel(Papel papel) {
        PapelUsuario papelAlvo = vincularPapel(papel);
        prepararRemocao(Papel.MORADOR, papelAlvo);

        assertRemocaoProibida(papelAlvo);
    }

    // ---------- Regras do usuário/papel alvo ----------

    @Test
    @DisplayName("Deve remover apenas o papel alvo e manter os demais")
    void deveRemoverApenasOPapelAlvo() {
        PapelUsuario morador = vincularPapel(Papel.MORADOR);
        PapelUsuario porteiro = vincularPapel(Papel.PORTEIRO);
        prepararRemocao(Papel.SINDICO, porteiro);

        assertRemovido(porteiro);

        assertEquals(1, usuarioAlvo.getPapeis().size());
        assertTrue(usuarioAlvoPossuiPapelComId(morador.getId()));
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando nenhum usuário possuir o papel")
    void deveLancarExcecaoQuandoUsuarioDoPapelNaoEncontrado() {
        UUID idPapel = UUID.randomUUID();
        when(usuarioRepository.findByPapeisId(idPapel)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> controller.removerPapel(idPapel));

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(usuarioContext);
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o papel não estiver na lista do usuário")
    void deveLancarExcecaoQuandoPapelNaoEncontradoNoUsuario() {
        vincularPapel(Papel.MORADOR);
        UUID idPapelInexistente = UUID.randomUUID();
        when(usuarioRepository.findByPapeisId(idPapelInexistente)).thenReturn(Optional.of(usuarioAlvo));

        assertThrows(RecursoNaoEncontradoException.class, () -> controller.removerPapel(idPapelInexistente));

        assertEquals(1, usuarioAlvo.getPapeis().size());
        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(usuarioContext);
    }
}
