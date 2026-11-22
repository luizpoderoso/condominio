package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenProviderTest {

    JwtTokenProvider provider;
    Usuario usuario;

    @BeforeEach
    void preparar() {
        provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", "ChaveDeTesteComPeloMenos32Caracteres!!");
        ReflectionTestUtils.setField(provider, "jwtExpirationMinutes", 60L);
        ReflectionTestUtils.setField(provider, "preAuthExpirationMinutes", 5L);

        usuario = new Usuario("Maria Souza", "maria@cond.com.br", "00000000000", LocalDate.of(1990, 1, 1), "hash", LocalDate.of(2026, 11, 12));
        usuario.setId(UUID.randomUUID());
        usuario.getPapeis().add(new PapelUsuario(Papel.MORADOR));
    }

    @Test
    void preAuthTokenDevolveOIdDoUsuarioENaoEhTokenDeAcesso() {
        String token = provider.gerarPreAuthToken(usuario);

        assertThat(provider.validarPreAuthToken(token)).isEqualTo(usuario.getId());
        var claims = provider.obterTodosOsDadosDoToken(token);
        assertThat(provider.ehTokenDeAcesso(claims)).isFalse();
        assertThat(claims.get("papel")).isNull();
    }

    @Test
    void tokenDeAcessoEhReconhecidoENaoServeComoPreAuth() {
        String token = provider.gerarToken(usuario, Papel.MORADOR);

        assertThat(provider.ehTokenDeAcesso(provider.obterTodosOsDadosDoToken(token))).isTrue();
        assertThatThrownBy(() -> provider.validarPreAuthToken(token))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void preAuthTokenAdulteradoOuExpiradoEhRecusado() {
        assertThatThrownBy(() -> provider.validarPreAuthToken("nao.e.jwt"))
                .isInstanceOf(ResponseStatusException.class);

        ReflectionTestUtils.setField(provider, "preAuthExpirationMinutes", -1L);
        String expirado = provider.gerarPreAuthToken(usuario);
        assertThatThrownBy(() -> provider.validarPreAuthToken(expirado))
                .isInstanceOf(ResponseStatusException.class);
    }
}
