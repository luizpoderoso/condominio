package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.CadastrarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManterUsuariosControllerCadastroTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    private static final String SENHA = "senhaForte123";
    private static final String SENHA_HASH = "$2a$10$hashDaSenha";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder encoder;

    @Mock
    private UsuarioContext usuarioContext;

    @Spy
    private Clock clock = RELOGIO;

    @InjectMocks
    private ManterUsuariosController controller;

    private CadastrarUsuarioRequestDTO requisicao;

    @BeforeEach
    void setUp() {
        requisicao = new CadastrarUsuarioRequestDTO(
                "Maria da Silva",
                "maria@email.com",
                "12345678909",
                LocalDate.of(1990, 5, 20),
                SENHA
        );
    }

    @Test
    @DisplayName("Deve cadastrar o usuário e responder 201 com os dados cadastrados")
    void deveCadastrarUsuarioComSucesso() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(false);
        when(encoder.encode(SENHA)).thenReturn(SENHA_HASH);
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.ADMINISTRADOR));

        ResponseEntity<UsuarioDTO> resposta = controller.cadastrarUsuario(requisicao);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        UsuarioDTO corpo = resposta.getBody();
        assertNotNull(corpo);
        assertEquals(requisicao.nomeCompleto(), corpo.nomeCompleto());
        assertEquals(requisicao.email(), corpo.email());
        assertEquals(requisicao.cpf(), corpo.cpf());
        assertEquals(requisicao.dataNascimento(), corpo.dataNascimento());
    }

    @Test
    @DisplayName("Deve salvar o usuário com os dados da requisição e status ativo")
    void deveSalvarUsuarioComDadosDaRequisicao() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(false);
        when(encoder.encode(SENHA)).thenReturn(SENHA_HASH);
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.ADMINISTRADOR));

        controller.cadastrarUsuario(requisicao);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertEquals(requisicao.nomeCompleto(), salvo.getNomeCompleto());
        assertEquals(requisicao.email(), salvo.getEmail());
        assertEquals(requisicao.cpf(), salvo.getCpf());
        assertEquals(requisicao.dataNascimento(), salvo.getDataNascimento());
        assertEquals(StatusUsuario.ATIVO, salvo.getStatus());
    }

    @Test
    @DisplayName("Deve salvar a senha com hash e nunca em texto puro")
    void deveSalvarSenhaComHash() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(false);
        when(encoder.encode(SENHA)).thenReturn(SENHA_HASH);
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.ADMINISTRADOR));

        controller.cadastrarUsuario(requisicao);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());

        verify(encoder).encode(SENHA);
        assertEquals(SENHA_HASH, captor.getValue().getSenha());
        assertNotEquals(SENHA, captor.getValue().getSenha());
    }

    @Test
    @DisplayName("Deve lançar ConflitoException quando o e-mail ou o CPF já estiver cadastrado")
    void deveLancarExcecaoQuandoUsuarioJaCadastrado() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(true);

        assertThrows(ConflitoException.class, () -> controller.cadastrarUsuario(requisicao));

        verify(usuarioRepository, never()).save(any());
        verifyNoInteractions(encoder);
    }

    @Test
    @DisplayName("Porteiro deve cadastrar usuário já com papel MORADOR atribuído")
    void porteiroCadastraUsuarioComPapelMorador() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(false);
        when(encoder.encode(SENHA)).thenReturn(SENHA_HASH);
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.PORTEIRO));

        controller.cadastrarUsuario(requisicao);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertTrue(salvo.getPapeis().stream().anyMatch(p -> p.getPapel() == Papel.MORADOR),
                "Usuário criado por porteiro deve ter o papel MORADOR");
    }

    @Test
    @DisplayName("Administrador deve cadastrar usuário sem papel atribuído automaticamente")
    void administradorCadastraUsuarioSemPapelAutomatico() {
        when(usuarioRepository.existsByEmailOrCpf(requisicao.email(), requisicao.cpf())).thenReturn(false);
        when(encoder.encode(SENHA)).thenReturn(SENHA_HASH);
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.ADMINISTRADOR));

        controller.cadastrarUsuario(requisicao);

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        Usuario salvo = captor.getValue();

        assertTrue(salvo.getPapeis().isEmpty(),
                "Usuário criado por administrador não deve ter papel atribuído automaticamente");
    }
}
