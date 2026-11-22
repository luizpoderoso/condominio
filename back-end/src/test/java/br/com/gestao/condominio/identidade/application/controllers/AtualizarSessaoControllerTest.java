package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.security.JwtTokenProvider;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Atualizar sessão: troca um refresh token válido por um novo token de acesso e um novo refresh token. */
class AtualizarSessaoControllerTest {

    UsuarioRepository usuarioRepository;
    SessaoRepository sessaoRepository;
    JwtTokenProvider jwtTokenProvider;
    AtualizarSessaoController controller;
    Usuario usuario;
    Sessao sessao;
    String refreshToken;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        sessaoRepository = mock(SessaoRepository.class);
        jwtTokenProvider = new JwtTokenProvider();
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtSecret", "ChaveDeTesteComPeloMenos32Caracteres!!");
        ReflectionTestUtils.setField(jwtTokenProvider, "jwtExpirationMinutes", 60L);
        controller = new AtualizarSessaoController(usuarioRepository, sessaoRepository, jwtTokenProvider);

        usuario = new Usuario("Maria Souza", "maria@cond.com.br", "00000000000", LocalDate.of(1990, 1, 1), "hash", LocalDate.of(2026, 11, 12));
        usuario.setId(UUID.randomUUID());
        usuario.getPapeis().add(new PapelUsuario(Papel.SINDICO));
        usuario.getPapeis().add(new PapelUsuario(Papel.MORADOR));

        refreshToken = UUID.randomUUID().toString();
        sessao = new Sessao(usuario.getId(), refreshToken, Papel.SINDICO);

        when(sessaoRepository.findByToken(refreshToken)).thenReturn(Optional.of(sessao));
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
    }

    private SessaoAutorizadaDTO atualizar() {
        return controller.atualizarSessao(new AtualizarSessaoRequestDTO(refreshToken));
    }

    private void assertNenhumaSessaoAlterada() {
        verify(sessaoRepository, never()).revogarSessoesAtivasDoUsuario(any(), any());
        verify(sessaoRepository, never()).save(any());
    }

    @Test
    void atualizarDevolveNovoTokenDeAcessoComOPapelDaSessao() {
        SessaoAutorizadaDTO resposta = atualizar();

        assertThat(resposta.papel()).isEqualTo("SINDICO");
        Claims claims = jwtTokenProvider.obterTodosOsDadosDoToken(resposta.token());
        assertThat(jwtTokenProvider.ehTokenDeAcesso(claims)).isTrue();
        assertThat(claims.getSubject()).isEqualTo(usuario.getId().toString());
        assertThat(claims.get("papel", String.class)).isEqualTo("SINDICO");
    }

    @Test
    void atualizarDevolveNovoRefreshTokenEmFormatoUuidDiferenteDoAnterior() {
        SessaoAutorizadaDTO resposta = atualizar();

        assertThat(resposta.refreshToken()).isNotEqualTo(refreshToken);
        assertThat(UUID.fromString(resposta.refreshToken()).toString()).isEqualTo(resposta.refreshToken());
    }

    @Test
    void atualizarRevogaAsSessoesAtivasEAbreUmaNovaComOMesmoPapel() {
        SessaoAutorizadaDTO resposta = atualizar();

        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(usuario.getId()), any(Instant.class));
        ArgumentCaptor<Sessao> captor = ArgumentCaptor.forClass(Sessao.class);
        verify(sessaoRepository).save(captor.capture());
        Sessao nova = captor.getValue();
        assertThat(nova.getIdUsuario()).isEqualTo(usuario.getId());
        assertThat(nova.getToken()).isEqualTo(resposta.refreshToken());
        assertThat(nova.getPapel()).isEqualTo(Papel.SINDICO);
        assertThat(nova.ehValida()).isTrue();
    }

    @Test
    void refreshTokenInexistenteResponde401() {
        refreshToken = UUID.randomUUID().toString();
        when(sessaoRepository.findByToken(refreshToken)).thenReturn(Optional.empty());

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertNenhumaSessaoAlterada();
    }

    @Test
    void sessaoExpiradaResponde401() {
        sessao.setDataExpiracao(Instant.now().minus(1, ChronoUnit.MINUTES));

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertNenhumaSessaoAlterada();
    }

    @Test
    void sessaoRevogadaResponde401() {
        // Ex.: refresh token já usado numa atualização anterior, logout ou conta inativada
        sessao.revogar();

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertNenhumaSessaoAlterada();
    }

    @Test
    void usuarioInexistenteResponde401() {
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertNenhumaSessaoAlterada();
    }

    @Test
    void usuarioInativoResponde401() {
        usuario.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        assertNenhumaSessaoAlterada();
    }

    @Test
    void usuarioQuePerdeuOPapelDaSessaoResponde403SemAbrirNovaSessao() {
        usuario.getPapeis().removeIf(papelUsuario -> papelUsuario.getPapel() == Papel.SINDICO);

        assertThatThrownBy(this::atualizar)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        // A revogação acontece antes do gerarToken, mas o @Transactional desfaz tudo ao lançar a exceção
        verify(sessaoRepository, never()).save(any());
    }
}
