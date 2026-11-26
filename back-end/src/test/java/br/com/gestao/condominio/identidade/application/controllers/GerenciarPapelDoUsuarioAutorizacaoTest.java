package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração da autorização dos endpoints de papéis (POST /papeis e DELETE /papeis/{id}).
 * O GerenciarPapelDoUsuarioControllerTest chama o controller direto e não passa pelo @PreAuthorize;
 * aqui a requisição passa pelo SecurityFilter, como no sistema real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class})
class GerenciarPapelDoUsuarioAutorizacaoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    private UUID idPorteiro;
    private UUID idUsuarioAlvo;

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE sessao, vinculo_habitacional, papel_usuario, usuario CASCADE");

        idPorteiro = inserirUsuario("porteiro@teste.com", "99999999999");
        inserirPapel(idPorteiro, "PORTEIRO");

        idUsuarioAlvo = inserirUsuario("alvo@teste.com", "11111111111");
    }

    @Test
    @DisplayName("Porteiro não deve conseguir adicionar o papel de Morador")
    void porteiroNaoDeveAdicionarPapel() throws Exception {
        mockMvc.perform(post("/api/papeis")
                        .with(autenticacao.como(idPorteiro, "PORTEIRO"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idUsuario\": \"" + idUsuarioAlvo + "\", \"papel\": \"MORADOR\"}"))
                .andExpect(status().isForbidden());

        assertThat(papeisDo(idUsuarioAlvo)).isEmpty();
    }

    @Test
    @DisplayName("Porteiro não deve conseguir remover papel")
    void porteiroNaoDeveRemoverPapel() throws Exception {
        UUID idPapel = inserirPapel(idUsuarioAlvo, "MORADOR");

        mockMvc.perform(delete("/api/papeis/" + idPapel)
                        .with(autenticacao.como(idPorteiro, "PORTEIRO")))
                .andExpect(status().isForbidden());

        assertThat(papeisDo(idUsuarioAlvo)).containsExactly("MORADOR");
    }

    // ---------- Auxiliares ----------

    private UUID inserirUsuario(String email, String cpf) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Usuário Teste', ?, ?, DATE '1990-01-01', 'hash', 'ATIVO'::status_usuario)
                """, id, email, cpf);
        return id;
    }

    private UUID inserirPapel(UUID idUsuario, String papel) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO papel_usuario (id_papel, id_usuario, papel) VALUES (?, ?, ?::papel)",
                id, idUsuario, papel);
        return id;
    }

    private List<String> papeisDo(UUID idUsuario) {
        return jdbc.queryForList("SELECT papel::text FROM papel_usuario WHERE id_usuario = ?",
                String.class, idUsuario);
    }
}
