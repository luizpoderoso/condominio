package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.identidade.application.dtos.PapelUsuarioDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.core.interfaces.FinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.*;

/** Manter usuários: consulta de detalhes do usuário (GET /usuarios/{id}) */
@ExtendWith(MockitoExtension.class)
class ManterUsuariosControllerConsultaTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    private static final UUID ID = UUID.randomUUID();

    @Mock UsuarioRepository usuarioRepository;
    @Mock UsuarioContext usuarioContext;
    @Mock SessaoRepository sessaoRepository;
    @Mock
    FinancasIntegrationService financasIntegrationService;
    @Mock PasswordEncoder encoder;

    ManterUsuariosController controller;
    Usuario usuario;

    @BeforeEach
    void preparar() {
        controller = new ManterUsuariosController(usuarioContext, usuarioRepository, sessaoRepository, financasIntegrationService, encoder, RELOGIO);
        lenient().when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.SINDICO));

        usuario = new Usuario("Maria da Silva", "maria@email.com", "12345678909",
                LocalDate.of(1990, 5, 20), "hash", LocalDate.now(RELOGIO));
        usuario.setId(ID);
    }

    private PapelUsuario vincularPapel(Papel papel) {
        PapelUsuario papelUsuario = new PapelUsuario(papel);
        papelUsuario.setId(UUID.randomUUID());
        usuario.getPapeis().add(papelUsuario);
        return papelUsuario;
    }

    @Test
    @DisplayName("Deve devolver os dados do usuário")
    void deveDevolverDadosDoUsuario() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        UsuarioDTO resposta = controller.verDetalhes(ID);

        assertThat(resposta.id()).isEqualTo(ID);
        assertThat(resposta.nomeCompleto()).isEqualTo("Maria da Silva");
        assertThat(resposta.email()).isEqualTo("maria@email.com");
        assertThat(resposta.cpf()).isEqualTo("12345678909");
        assertThat(resposta.dataNascimento()).isEqualTo(LocalDate.of(1990, 5, 20));
    }

    @Test
    @DisplayName("Deve devolver os papéis do usuário com id e nome")
    void deveDevolverPapeisDoUsuario() {
        PapelUsuario morador = vincularPapel(Papel.MORADOR);
        PapelUsuario sindico = vincularPapel(Papel.SINDICO);
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        UsuarioDTO resposta = controller.verDetalhes(ID);

        assertThat(resposta.papeis()).isPresent();
        assertThat(resposta.papeis().get()).containsExactly(
                new PapelUsuarioDTO(morador.getId(), "MORADOR"),
                new PapelUsuarioDTO(sindico.getId(), "SINDICO"));
    }

    @Test
    @DisplayName("Deve devolver lista de papéis vazia quando o usuário não tiver papéis")
    void deveDevolverPapeisVaziosQuandoUsuarioSemPapeis() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        UsuarioDTO resposta = controller.verDetalhes(ID);

        assertThat(resposta.papeis()).isPresent();
        assertThat(resposta.papeis().get()).isEmpty();
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        when(usuarioRepository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.verDetalhes(ID))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    @DisplayName("Porteiro não deve consultar usuário sem papel de morador")
    void porteiroNaoDeveConsultarUsuarioSemPapelMorador() {
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.PORTEIRO));
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> controller.verDetalhes(ID))
                .isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    @DisplayName("Porteiro pode consultar usuário com papel de morador")
    void porteiroPodeConsultarUsuarioComPapelMorador() {
        vincularPapel(Papel.MORADOR);
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.PORTEIRO));
        when(usuarioRepository.findById(ID)).thenReturn(Optional.of(usuario));

        UsuarioDTO resposta = controller.verDetalhes(ID);

        assertThat(resposta.id()).isEqualTo(ID);
    }
}
