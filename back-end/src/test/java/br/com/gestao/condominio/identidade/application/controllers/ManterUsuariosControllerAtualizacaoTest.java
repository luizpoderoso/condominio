package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Manter usuários: atualização de dados cadastrais pelo administrador (PATCH /usuarios/{id}) */
@ExtendWith(MockitoExtension.class)
class ManterUsuariosControllerAtualizacaoTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    private static final UUID ID_ALVO = UUID.randomUUID();
    private static final UUID ID_ADMIN = UUID.randomUUID();

    private static final String NOME = "Maria da Silva";
    private static final String EMAIL = "maria@email.com";
    private static final String CPF = "12345678909";
    private static final LocalDate NASCIMENTO = LocalDate.of(1990, 5, 20);

    private static final String NOVO_NOME = "Maria Souza";
    private static final String NOVO_EMAIL = "maria.souza@email.com";
    private static final String NOVO_CPF = "11144477735";
    private static final LocalDate NOVO_NASCIMENTO = LocalDate.of(1991, 6, 21);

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

        usuarioAlvo = new Usuario(NOME, EMAIL, CPF, NASCIMENTO, "hash", LocalDate.now(RELOGIO));
        usuarioAlvo.setId(ID_ALVO);

        lenient().when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(ID_ADMIN, Papel.ADMINISTRADOR));
    }

    private void usuarioAlvoExiste() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.of(usuarioAlvo));
    }

    private static AtualizarUsuarioRequestDTO requisicao(String nome, String email, String cpf, LocalDate nascimento) {
        return new AtualizarUsuarioRequestDTO(
                Optional.ofNullable(nome), Optional.ofNullable(email),
                Optional.ofNullable(cpf), Optional.ofNullable(nascimento));
    }

    private void assertDadosOriginais() {
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo(NOME);
        assertThat(usuarioAlvo.getEmail()).isEqualTo(EMAIL);
        assertThat(usuarioAlvo.getCpf()).isEqualTo(CPF);
        assertThat(usuarioAlvo.getDataNascimento()).isEqualTo(NASCIMENTO);
    }

    // ---------- Sucesso ----------

    @Test
    @DisplayName("Deve atualizar apenas o nome, mantendo os demais campos, e responder 200")
    void deveAtualizarApenasNome() {
        usuarioAlvoExiste();

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO, requisicao(NOVO_NOME, null, null, null));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resposta.getBody()).isNotNull();
        assertThat(resposta.getBody().nomeCompleto()).isEqualTo(NOVO_NOME);
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo(NOVO_NOME);
        assertThat(usuarioAlvo.getEmail()).isEqualTo(EMAIL);
        assertThat(usuarioAlvo.getCpf()).isEqualTo(CPF);
        assertThat(usuarioAlvo.getDataNascimento()).isEqualTo(NASCIMENTO);
        verify(usuarioRepository).save(usuarioAlvo);
        verify(usuarioRepository, never()).existsByEmail(anyString());
        verify(usuarioRepository, never()).existsByCpf(anyString());
    }

    @Test
    @DisplayName("Deve atualizar apenas a data de nascimento")
    void deveAtualizarApenasDataNascimento() {
        usuarioAlvoExiste();

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO, requisicao(null, null, null, NOVO_NASCIMENTO));

        assertThat(resposta.getBody().dataNascimento()).isEqualTo(NOVO_NASCIMENTO);
        assertThat(usuarioAlvo.getDataNascimento()).isEqualTo(NOVO_NASCIMENTO);
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo(NOME);
        verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve atualizar o e-mail quando ele não estiver em uso")
    void deveAtualizarEmailDisponivel() {
        usuarioAlvoExiste();
        when(usuarioRepository.existsByEmail(NOVO_EMAIL)).thenReturn(false);

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO, requisicao(null, NOVO_EMAIL, null, null));

        assertThat(resposta.getBody().email()).isEqualTo(NOVO_EMAIL);
        assertThat(usuarioAlvo.getEmail()).isEqualTo(NOVO_EMAIL);
        verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve atualizar o CPF quando ele não estiver em uso")
    void deveAtualizarCpfDisponivel() {
        usuarioAlvoExiste();
        when(usuarioRepository.existsByCpf(NOVO_CPF)).thenReturn(false);

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO, requisicao(null, null, NOVO_CPF, null));

        assertThat(resposta.getBody().cpf()).isEqualTo(NOVO_CPF);
        assertThat(usuarioAlvo.getCpf()).isEqualTo(NOVO_CPF);
        verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve atualizar todos os campos de uma vez")
    void deveAtualizarTodosOsCampos() {
        usuarioAlvoExiste();
        when(usuarioRepository.existsByEmail(NOVO_EMAIL)).thenReturn(false);
        when(usuarioRepository.existsByCpf(NOVO_CPF)).thenReturn(false);

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO,
                requisicao(NOVO_NOME, NOVO_EMAIL, NOVO_CPF, NOVO_NASCIMENTO));

        UsuarioDTO corpo = resposta.getBody();
        assertThat(corpo).isNotNull();
        assertThat(corpo.nomeCompleto()).isEqualTo(NOVO_NOME);
        assertThat(corpo.email()).isEqualTo(NOVO_EMAIL);
        assertThat(corpo.cpf()).isEqualTo(NOVO_CPF);
        assertThat(corpo.dataNascimento()).isEqualTo(NOVO_NASCIMENTO);
        verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Reenviar o e-mail e o CPF atuais não deve gerar conflito nem consultar o repositório")
    void naoDeveConflitarAoReenviarEmailECpfAtuais() {
        usuarioAlvoExiste();

        ResponseEntity<UsuarioDTO> resposta = controller.atualizarUsuario(ID_ALVO, requisicao(NOVO_NOME, EMAIL, CPF, null));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo(NOVO_NOME);
        assertThat(usuarioAlvo.getEmail()).isEqualTo(EMAIL);
        assertThat(usuarioAlvo.getCpf()).isEqualTo(CPF);
        verify(usuarioRepository, never()).existsByEmail(anyString());
        verify(usuarioRepository, never()).existsByCpf(anyString());
        verify(usuarioRepository).save(usuarioAlvo);
    }

    // ---------- Falhas ----------

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir")
    void deveFalharQuandoUsuarioNaoExiste() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(NOVO_NOME, null, null, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException ao tentar editar um usuário inativo")
    void deveFalharQuandoUsuarioInativo() {
        usuarioAlvo.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);
        usuarioAlvoExiste();
        String nomeAnonimizado = usuarioAlvo.getNomeCompleto();

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(NOVO_NOME, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuarioAlvo.getNomeCompleto()).isEqualTo(nomeAnonimizado);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o administrador tentar editar os próprios dados")
    void deveFalharAoEditarOsPropriosDados() {
        usuarioAlvoExiste();
        // Instância diferente com o mesmo valor, como acontece em produção (id vindo do token x id vindo do banco)
        UUID idLogado = UUID.fromString(ID_ALVO.toString());
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(idLogado, Papel.ADMINISTRADOR));

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(NOVO_NOME, null, null, null)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertDadosOriginais();
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve responder 400 quando nenhum campo for enviado")
    void deveFalharQuandoNenhumCampoEnviado() {
        usuarioAlvoExiste();

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(null, null, null, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o novo e-mail já estiver em uso")
    void deveFalharQuandoEmailEmUso() {
        usuarioAlvoExiste();
        when(usuarioRepository.existsByEmail(NOVO_EMAIL)).thenReturn(true);

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(null, NOVO_EMAIL, null, null)))
                .isInstanceOf(ConflitoException.class);

        assertThat(usuarioAlvo.getEmail()).isEqualTo(EMAIL);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o novo CPF já estiver em uso")
    void deveFalharQuandoCpfEmUso() {
        usuarioAlvoExiste();
        when(usuarioRepository.existsByCpf(NOVO_CPF)).thenReturn(true);

        assertThatThrownBy(() -> controller.atualizarUsuario(ID_ALVO, requisicao(null, null, NOVO_CPF, null)))
                .isInstanceOf(ConflitoException.class);

        assertThat(usuarioAlvo.getCpf()).isEqualTo(CPF);
        verify(usuarioRepository, never()).save(any());
    }
}
