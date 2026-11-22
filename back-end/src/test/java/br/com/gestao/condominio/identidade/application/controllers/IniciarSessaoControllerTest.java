package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.security.JwtTokenProvider;
import br.com.gestao.condominio.identidade.application.dtos.IniciarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.PreAutenticacaoDTO;
import br.com.gestao.condominio.identidade.application.dtos.SelecionarPapelRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IniciarSessaoControllerTest {

    static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    static final String EMAIL = "maria@cond.com.br";
    static final String SENHA = "senha123";

    UsuarioRepository usuarioRepository;
    SessaoRepository sessaoRepository;
    JwtTokenProvider jwtTokenProvider;
    IniciarSessaoController controller;
    Usuario usuario;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        sessaoRepository = mock(SessaoRepository.class);
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", "ChaveDeTesteComPeloMenos32Caracteres!!");
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationMinutes", 60L);
        ReflectionTestUtils.setField(jwtTokenProvider, "preAuthExpirationMinutes", 5L);
        controller = new IniciarSessaoController(usuarioRepository, jwtTokenProvider, ENCODER, sessaoRepository);

        usuario = new Usuario("Maria Souza", EMAIL, "00000000000", LocalDate.of(1990, 1, 1), ENCODER.encode(SENHA), LocalDate.of(2026, 11, 12));
        usuario.setId(UUID.randomUUID());
        usuario.getPapeis().add(new PapelUsuario(Papel.SINDICO));
        usuario.getPapeis().add(new PapelUsuario(Papel.MORADOR));
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario));
    }

    @Test
    void loginDevolvePreAuthTokenEOsPapeisDoUsuarioSemAbrirSessao() {
        PreAutenticacaoDTO resposta = controller.iniciarSessao(new IniciarSessaoRequestDTO(EMAIL, SENHA)).getBody();

        assertThat(resposta).isNotNull();
        assertThat(resposta.papeis()).containsExactly(Papel.MORADOR, Papel.SINDICO);
        assertThat(jwtTokenProvider.validarPreAuthToken(resposta.preAuthToken())).isEqualTo(usuario.getId());
        verifyNoInteractions(sessaoRepository);
    }

    @Test
    void loginComSenhaErradaResponde401() {
        assertThatThrownBy(() -> controller.iniciarSessao(new IniciarSessaoRequestDTO(EMAIL, "errada1")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void loginDeUsuarioInativoResponde401() {
        usuario.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);

        assertThatThrownBy(() -> controller.iniciarSessao(new IniciarSessaoRequestDTO(EMAIL, SENHA)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void selecionarPapelTrocaPreAuthPorTokenDeAcessoEAbreSessao() {
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        String preAuth = jwtTokenProvider.gerarPreAuthToken(usuario);

        SessaoAutorizadaDTO sessao = controller.selecionarPapel(new SelecionarPapelRequestDTO(preAuth, Papel.SINDICO)).getBody();

        assertThat(sessao).isNotNull();
        assertThat(sessao.papel()).isEqualTo("SINDICO");
        var claims = jwtTokenProvider.obterTodosOsDadosDoToken(sessao.token());
        assertThat(jwtTokenProvider.ehTokenDeAcesso(claims)).isTrue();
        assertThat(claims.get("papel", String.class)).isEqualTo("SINDICO");
        assertThat(claims.getSubject()).isEqualTo(usuario.getId().toString());
        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(usuario.getId()), any());
        verify(sessaoRepository).save(any(Sessao.class));
    }

    @Test
    void selecionarPapelQueOUsuarioNaoTemResponde403SemAbrirSessao() {
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        String preAuth = jwtTokenProvider.gerarPreAuthToken(usuario);

        assertThatThrownBy(() -> controller.selecionarPapel(new SelecionarPapelRequestDTO(preAuth, Papel.ADMINISTRADOR)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verifyNoInteractions(sessaoRepository);
    }

    @Test
    void selecionarPapelComTokenDeAcessoNoLugarDoPreAuthResponde401() {
        String tokenDeAcesso = jwtTokenProvider.gerarToken(usuario, Papel.MORADOR);

        assertThatThrownBy(() -> controller.selecionarPapel(new SelecionarPapelRequestDTO(tokenDeAcesso, Papel.SINDICO)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verifyNoInteractions(sessaoRepository);
    }

    @Test
    void selecionarPapelDeUsuarioInativadoAposEtapa1Responde401() {
        String preAuth = jwtTokenProvider.gerarPreAuthToken(usuario);
        usuario.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> controller.selecionarPapel(new SelecionarPapelRequestDTO(preAuth, Papel.MORADOR)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }
}
