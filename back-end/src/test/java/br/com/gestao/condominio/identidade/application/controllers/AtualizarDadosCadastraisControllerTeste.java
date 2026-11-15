package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarDadosCadastraisRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarDadosCadastraisViaAdminRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioResponseDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AtualizarDadosCadastraisControllerTest {

    // Encoder de verdade (custo 4 para ficar rápido), igual ao IniciarSessaoControllerTest
    static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    static final String SENHA = "senha123";

    UsuarioRepository usuarioRepository;
    AtualizarDadosCadastraisController controller;
    Usuario usuario;
    Claims claims;

    @BeforeEach
    void preparar() {
        // Repositório falso: não toca no banco, só responde o que mandarmos
        usuarioRepository = mock(UsuarioRepository.class);
        controller = new AtualizarDadosCadastraisController(usuarioRepository, ENCODER);

        // Usuário "salvo no banco" antes de cada teste
        usuario = new Usuario("Maria Souza", "maria@cond.com.br", "12345678909",
                LocalDate.of(1990, 1, 1), ENCODER.encode(SENHA));
        usuario.setId(UUID.randomUUID());

        // Simula o token: o controller só lê o subject (id do usuário)
        claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(usuario.getId().toString());

        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        // O mock devolveria null no save; aqui ele devolve o próprio usuário recebido
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
    }

    // Mesma ordem dos campos do record AtualizarDadosCadastraisRequestDTO
    private AtualizarDadosCadastraisRequestDTO pedido(String nomeCompleto, String cpf, LocalDate dataNascimento,
                                                      String email, String novaSenha, String senhaAtual) {
        return new AtualizarDadosCadastraisRequestDTO(nomeCompleto, cpf, dataNascimento, email, novaSenha, senhaAtual);
    }

    // Mesma ordem dos campos do record AtualizarDadosCadastraisViaAdminRequestDTO
    private AtualizarDadosCadastraisViaAdminRequestDTO pedidoAdmin(String nomeCompleto, String cpf,
                                                                   LocalDate dataNascimento, String email) {
        return new AtualizarDadosCadastraisViaAdminRequestDTO(nomeCompleto, cpf, dataNascimento, email);
    }

    // ===================== /meu-perfil =====================

    @Test
    @DisplayName("Atualiza os dados e grava CPF e e-mail normalizados")
    void atualizaDadosComSucesso() {
        // Arrange
        var dto = pedido("Maria S. Lima", "987.654.321-00", LocalDate.of(1991, 5, 20),
                "  Maria.Nova@Cond.com.br ", null, SENHA);

        // Act
        UsuarioResponseDTO resposta = controller.atualizarDadosPerfil(claims, dto).getBody();

        // Assert
        assertThat(resposta).isNotNull();
        assertThat(resposta.nomeCompleto()).isEqualTo("Maria S. Lima");
        assertThat(resposta.email()).isEqualTo("maria.nova@cond.com.br");
        assertThat(resposta.cpf()).isEqualTo("98765432100");
        assertThat(resposta.dataNascimento()).isEqualTo(LocalDate.of(1991, 5, 20));
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Troca a senha quando a nova senha é enviada")
    void trocaASenha() {
        controller.atualizarDadosPerfil(claims, pedido(null, null, null, null, "novaSenha456", SENHA));

        assertThat(ENCODER.matches("novaSenha456", usuario.getSenha())).isTrue();
        assertThat(ENCODER.matches(SENHA, usuario.getSenha())).isFalse();
    }

    @Test
    @DisplayName("Campos não enviados (null) não são alterados")
    void camposNullNaoAlteramNada() {
        String hashOriginal = usuario.getSenha();

        controller.atualizarDadosPerfil(claims, pedido("Maria Nova", null, null, null, null, SENHA));

        assertThat(usuario.getNomeCompleto()).isEqualTo("Maria Nova");
        assertThat(usuario.getCpf()).isEqualTo("12345678909");
        assertThat(usuario.getDataNascimento()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(usuario.getEmail()).isEqualTo("maria@cond.com.br");
        assertThat(usuario.getSenha()).isEqualTo(hashOriginal);
    }

    @Test
    @DisplayName("Rejeita quando a senha atual está errada e não altera nada")
    void senhaAtualErrada() {
        var dto = pedido("Outro Nome", null, null, null, null, "senhaErrada");

        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims, dto))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuario.getNomeCompleto()).isEqualTo("Maria Souza");
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejeita e-mail de outro usuário (a checagem usa o e-mail já normalizado)")
    void emailDuplicado() {
        when(usuarioRepository.existsByEmailAndIdNot("joao@cond.com.br", usuario.getId())).thenReturn(true);

        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims,
                pedido(null, null, null, "Joao@Cond.com.br", null, SENHA)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejeita CPF de outro usuário (a checagem usa o CPF já normalizado)")
    void cpfDuplicado() {
        when(usuarioRepository.existsByCpfAndIdNot("98765432100", usuario.getId())).thenReturn(true);

        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims,
                pedido(null, "987.654.321-00", null, null, null, SENHA)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejeita CPF que não tem 11 dígitos")
    void cpfInvalido() {
        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims,
                pedido(null, "abc", null, null, null, SENHA)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("CPF inválido.");

        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejeita data de nascimento de menor de 18 anos (RD02)")
    void menorDeIdade() {
        var dataDeMenor = LocalDate.now().minusYears(17);

        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims,
                pedido(null, null, dataDeMenor, null, null, SENHA)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuario.getDataNascimento()).isEqualTo(LocalDate.of(1990, 1, 1));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rejeita quando o usuário do token não existe mais")
    void usuarioNaoEncontrado() {
        when(usuarioRepository.findById(usuario.getId())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.atualizarDadosPerfil(claims,
                pedido("Qualquer", null, null, null, null, SENHA)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(usuarioRepository, never()).save(any());
    }

    // ===================== /via-admin/{id} =====================

    @Test
    @DisplayName("Admin atualiza dados de outro usuário sem alterar a senha dele")
    void adminAtualizaSemMexerNaSenha() {
        String hashOriginal = usuario.getSenha();

        UsuarioResponseDTO resposta = controller.atualizarDadosPerfilViaAdmin(usuario.getId(),
                pedidoAdmin("Maria Corrigida", null, null, "maria.corrigida@cond.com.br")).getBody();

        assertThat(resposta).isNotNull();
        assertThat(resposta.nomeCompleto()).isEqualTo("Maria Corrigida");
        assertThat(resposta.email()).isEqualTo("maria.corrigida@cond.com.br");
        assertThat(usuario.getSenha()).isEqualTo(hashOriginal);
        verify(usuarioRepository).save(usuario);
    }

    @Test
    @DisplayName("Admin não consegue gravar e-mail de outro usuário")
    void adminEmailDuplicado() {
        when(usuarioRepository.existsByEmailAndIdNot("joao@cond.com.br", usuario.getId())).thenReturn(true);

        assertThatThrownBy(() -> controller.atualizarDadosPerfilViaAdmin(usuario.getId(),
                pedidoAdmin(null, null, null, "joao@cond.com.br")))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(usuarioRepository, never()).save(any());
    }
    @Test
    @DisplayName("Admin altera CPF (normalizado) e data de nascimento")
    void adminAlteraCpfEDataNascimento() {
        UsuarioResponseDTO resposta = controller.atualizarDadosPerfilViaAdmin(usuario.getId(),
                pedidoAdmin(null, "987.654.321-00", LocalDate.of(1985, 3, 10), null)).getBody();

        assertThat(resposta).isNotNull();
        assertThat(resposta.cpf()).isEqualTo("98765432100");
        assertThat(resposta.dataNascimento()).isEqualTo(LocalDate.of(1985, 3, 10));
    }
}