package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.identidade.application.dtos.SenhaRedefinidaDTO;
import br.com.gestao.condominio.identidade.application.services.GeradorDeSenha;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Redefinir senha do usuário pelo administrador (POST /usuarios/{id}/redefinir-senha) */
@ExtendWith(MockitoExtension.class)
class RedefinirSenhaDoUsuarioControllerTest {

    private static final UUID ID_ALVO = UUID.randomUUID();
    private static final String NOVA_SENHA = "Abcd2345Efgh";
    private static final String HASH_ANTIGO = "hash-antigo";
    private static final String HASH_NOVO = "hash-novo";

    @Mock UsuarioRepository usuarioRepository;
    @Mock SessaoRepository sessaoRepository;
    @Mock PasswordEncoder encoder;
    @Mock GeradorDeSenha geradorDeSenha;

    RedefinirSenhaDoUsuarioController controller;
    Usuario usuarioAlvo;

    @BeforeEach
    void preparar() {
        controller = new RedefinirSenhaDoUsuarioController(usuarioRepository, sessaoRepository,
                encoder, geradorDeSenha);

        usuarioAlvo = new Usuario("Maria da Silva", "maria@email.com", "12345678909",
                LocalDate.of(1990, 5, 20), HASH_ANTIGO, LocalDate.of(2026, 11, 12));
        usuarioAlvo.setId(ID_ALVO);
    }

    private void usuarioAlvoExiste() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.of(usuarioAlvo));
    }

    private void senhaGeradaE(String senha, String hash) {
        when(geradorDeSenha.gerar()).thenReturn(senha);
        when(encoder.encode(senha)).thenReturn(hash);
    }

    private void assertNadaFoiAlterado() {
        assertThat(usuarioAlvo.getSenha()).isEqualTo(HASH_ANTIGO);
        verifyNoInteractions(geradorDeSenha, encoder);
        verify(sessaoRepository, never()).revogarSessoesAtivasDoUsuario(any(), any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve gravar a nova senha criptografada, revogar as sessões e salvar")
    void deveRedefinirSenhaComSucesso() {
        usuarioAlvoExiste();
        senhaGeradaE(NOVA_SENHA, HASH_NOVO);

        ResponseEntity<SenhaRedefinidaDTO> resposta = controller.redefinirSenha(ID_ALVO);

        assertThat(resposta.getStatusCode().value()).isEqualTo(200);
        assertThat(resposta.getBody()).isNotNull();
        assertThat(resposta.getBody().novaSenha()).isEqualTo(NOVA_SENHA);
        assertThat(usuarioAlvo.getSenha()).isEqualTo(HASH_NOVO);

        InOrder ordem = inOrder(sessaoRepository, usuarioRepository);
        ordem.verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(ID_ALVO), any(Instant.class));
        ordem.verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve gravar apenas o hash: a senha em texto puro vai só na resposta")
    void deveGravarApenasOHash() {
        usuarioAlvoExiste();
        senhaGeradaE(NOVA_SENHA, HASH_NOVO);

        controller.redefinirSenha(ID_ALVO);

        verify(encoder).encode(NOVA_SENHA);
        assertThat(usuarioAlvo.getSenha()).isNotEqualTo(NOVA_SENHA);
    }

    @Test
    @DisplayName("Deve impedir que a resposta com a senha seja guardada em cache")
    void deveImpedirCacheDaResposta() {
        usuarioAlvoExiste();
        senhaGeradaE(NOVA_SENHA, HASH_NOVO);

        ResponseEntity<SenhaRedefinidaDTO> resposta = controller.redefinirSenha(ID_ALVO);

        assertThat(resposta.getHeaders().getCacheControl()).contains("no-store");
    }

    @Test
    @DisplayName("Deve revogar as sessões com um instante próximo do momento da redefinição")
    void deveRevogarSessoesNoMomentoDaRedefinicao() {
        usuarioAlvoExiste();
        senhaGeradaE(NOVA_SENHA, HASH_NOVO);

        Instant antes = Instant.now();
        controller.redefinirSenha(ID_ALVO);
        Instant depois = Instant.now();

        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(ID_ALVO),
                argThat(instante -> !instante.isBefore(antes) && !instante.isAfter(depois)));
    }

    @Test
    @DisplayName("Deve lançar RecursoNaoEncontradoException quando o usuário não existir")
    void deveLancarExcecaoQuandoUsuarioNaoEncontrado() {
        when(usuarioRepository.findById(ID_ALVO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.redefinirSenha(ID_ALVO))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verifyNoInteractions(geradorDeSenha, encoder);
        verify(sessaoRepository, never()).revogarSessoesAtivasDoUsuario(any(), any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Deve permitir que o administrador redefina a própria senha")
    void devePermitirRedefinirAPropriaSenha() {
        usuarioAlvoExiste();
        senhaGeradaE(NOVA_SENHA, HASH_NOVO);

        ResponseEntity<SenhaRedefinidaDTO> resposta = controller.redefinirSenha(ID_ALVO);
        assertThat(resposta.getBody()).isNotNull();
        assertThat(resposta.getBody().novaSenha()).isEqualTo(NOVA_SENHA);
        assertThat(usuarioAlvo.getSenha()).isEqualTo(HASH_NOVO);
        verify(sessaoRepository).revogarSessoesAtivasDoUsuario(eq(ID_ALVO), any(Instant.class));
        verify(usuarioRepository).save(usuarioAlvo);
    }

    @Test
    @DisplayName("Deve lançar RegraDeNegocioException quando o usuário estiver inativo")
    void deveLancarExcecaoQuandoUsuarioInativo() {
        usuarioAlvo.setStatus(StatusUsuario.INATIVO, usuarioSemPendencias -> false);
        usuarioAlvoExiste();

        assertThatThrownBy(() -> controller.redefinirSenha(ID_ALVO))
                .isInstanceOf(RegraDeNegocioException.class);

        assertNadaFoiAlterado();
    }

    @Test
    @DisplayName("Deve restringir a rota ao Administrador")
    void deveRestringirAoAdministrador() {
        PreAuthorize autorizacao = RedefinirSenhaDoUsuarioController.class.getAnnotation(PreAuthorize.class);

        assertThat(autorizacao).isNotNull();
        assertThat(autorizacao.value()).isEqualTo("hasRole('ADMINISTRADOR')");
    }
}
