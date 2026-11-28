package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração dos endpoints de vínculo habitacional (POST /vinculos e DELETE /vinculos/{id}).
 * Usa Postgres real (Testcontainers) com o schema do Flyway, para garantir que o vínculo
 * é de fato persistido e que as regras de autorização (@PreAuthorize) são aplicadas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class})
class GerenciarVinculosAUnidadeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    private UUID idLogado;
    private UUID idMorador;
    private UUID idUnidadeA101;
    private UUID idUnidadeA102;

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, papel_usuario, usuario CASCADE");

        idLogado = inserirUsuario("sindico@teste.com", "99999999999", "ATIVO");
        inserirPapel(idLogado, "SINDICO");

        idMorador = inserirUsuario("morador@teste.com", "11111111111", "ATIVO");
        inserirPapel(idMorador, "MORADOR");

        idUnidadeA101 = inserirUnidade("101", "A");
        idUnidadeA102 = inserirUnidade("102", "A");
    }

    // ---------- Sucesso ----------

    @ParameterizedTest(name = "{0} pode adicionar vínculo")
    @ValueSource(strings = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    @DisplayName("Papéis autorizados devem conseguir adicionar vínculo e ele deve ser persistido")
    void papeisAutorizadosDevemAdicionarVinculo(String papel) throws Exception {
        adicionar(idMorador, idUnidadeA101, papel)
                .andExpect(status().isOk());

        assertThat(unidadesVinculadas(idMorador)).containsExactly(idUnidadeA101);
    }

    @Test
    @DisplayName("Deve manter os vínculos existentes ao adicionar um novo")
    void deveManterVinculosExistentes() throws Exception {
        vincular(idMorador, idUnidadeA101);

        adicionar(idMorador, idUnidadeA102, "SINDICO")
                .andExpect(status().isOk());

        assertThat(unidadesVinculadas(idMorador)).containsExactlyInAnyOrder(idUnidadeA101, idUnidadeA102);
    }

    // ---------- Autorização ----------

    @Test
    @DisplayName("Morador não deve conseguir adicionar vínculo")
    void moradorNaoDeveAdicionarVinculo() throws Exception {
        adicionar(idMorador, idUnidadeA101, "MORADOR")
                .andExpect(status().isForbidden());

        assertThat(unidadesVinculadas(idMorador)).isEmpty();
    }

    @Test
    @DisplayName("Requisição sem autenticação deve ser rejeitada")
    void requisicaoSemAutenticacaoDeveSerRejeitada() throws Exception {
        mockMvc.perform(post("/api/vinculos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo(idMorador, idUnidadeA101)))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));

        assertThat(unidadesVinculadas(idMorador)).isEmpty();
    }

    // ---------- Regras de negócio ----------

    @Test
    @DisplayName("Deve retornar 404 quando o usuário não existir")
    void deveRetornar404QuandoUsuarioNaoExistir() throws Exception {
        adicionar(UUID.randomUUID(), idUnidadeA101, "SINDICO")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Usuário não foi encontrado."));
    }

    @Test
    @DisplayName("Deve retornar 404 quando a unidade habitacional não existir")
    void deveRetornar404QuandoUnidadeNaoExistir() throws Exception {
        adicionar(idMorador, UUID.randomUUID(), "SINDICO")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Unidade Habitacional não encontrada"));

        assertThat(unidadesVinculadas(idMorador)).isEmpty();
    }

    @Test
    @DisplayName("Deve retornar 422 quando a unidade habitacional estiver inativa")
    void deveRetornar422QuandoUnidadeInativa() throws Exception {
        UUID idUnidadeInativa = inserirUnidade("103", "A");
        jdbc.update("UPDATE unidade_habitacional SET status_atividade = 'INATIVO'::status_atividade WHERE id_unidade = ?", idUnidadeInativa);

        adicionar(idMorador, idUnidadeInativa, "SINDICO")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value("Não é possível vincular um morador a uma unidade habitacional inativa."));

        assertThat(unidadesVinculadas(idMorador)).isEmpty();
    }

    @Test
    @DisplayName("Deve retornar 422 quando o usuário estiver inativo")
    void deveRetornar422QuandoUsuarioInativo() throws Exception {
        UUID idInativo = inserirUsuario("inativo@teste.com", "22222222222", "INATIVO");
        inserirPapel(idInativo, "MORADOR");

        adicionar(idInativo, idUnidadeA101, "SINDICO")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("usuário inativo")));

        assertThat(unidadesVinculadas(idInativo)).isEmpty();
    }

    @Test
    @DisplayName("Deve retornar 422 quando o usuário não for morador")
    void deveRetornar422QuandoUsuarioNaoForMorador() throws Exception {
        UUID idPorteiro = inserirUsuario("porteiro@teste.com", "33333333333", "ATIVO");
        inserirPapel(idPorteiro, "PORTEIRO");

        adicionar(idPorteiro, idUnidadeA101, "SINDICO")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("precisa ser morador")));

        assertThat(unidadesVinculadas(idPorteiro)).isEmpty();
    }

    @Test
    @DisplayName("Deve retornar 409 quando o usuário já estiver vinculado à unidade")
    void deveRetornar409QuandoVinculoJaExistir() throws Exception {
        vincular(idMorador, idUnidadeA101);

        // o id chega pela requisição como uma nova instância de UUID, como acontece de verdade
        adicionar(idMorador, UUID.fromString(idUnidadeA101.toString()), "SINDICO")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O usuário já está vinculado a essa unidade habitacional."));

        assertThat(unidadesVinculadas(idMorador)).containsExactly(idUnidadeA101);
    }

    // ---------- Validação do corpo ----------

    @Test
    @DisplayName("Deve retornar 400 quando o id do usuário não for informado")
    void deveRetornar400SemIdUsuario() throws Exception {
        enviar("{\"idUnidade\": \"" + idUnidadeA101 + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O id do usuário é obrigatório."));
    }

    @Test
    @DisplayName("Deve retornar 400 quando o id da unidade não for informado")
    void deveRetornar400SemIdUnidade() throws Exception {
        enviar("{\"idUsuario\": \"" + idMorador + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("O id da unidade é obrigatório."));

        assertThat(unidadesVinculadas(idMorador)).isEmpty();
    }

    // =====================================================================
    // Remoção de vínculo (DELETE /vinculos/{id})
    // =====================================================================

    @ParameterizedTest(name = "{0} pode remover vínculo")
    @ValueSource(strings = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    @DisplayName("Papéis autorizados devem conseguir remover vínculo e ele deve sumir do banco")
    void papeisAutorizadosDevemRemoverVinculo(String papel) throws Exception {
        UUID idVinculo = vincular(idMorador, idUnidadeA101);

        remover(idVinculo.toString(), papel)
                .andExpect(status().isOk());

        assertThat(vinculoExiste(idVinculo)).isFalse();
    }

    @Test
    @DisplayName("Deve remover apenas o vínculo alvo e manter os demais")
    void deveRemoverApenasOVinculoAlvo() throws Exception {
        UUID idVinculoA101 = vincular(idMorador, idUnidadeA101);
        UUID idVinculoA102 = vincular(idMorador, idUnidadeA102);

        remover(idVinculoA101.toString(), "SINDICO")
                .andExpect(status().isOk());

        assertThat(vinculoExiste(idVinculoA101)).isFalse();
        assertThat(vinculoExiste(idVinculoA102)).isTrue();
        assertThat(unidadesVinculadas(idMorador)).containsExactly(idUnidadeA102);
    }

    @Test
    @DisplayName("Não deve afetar vínculos de outros usuários na mesma unidade")
    void naoDeveAfetarVinculosDeOutrosUsuarios() throws Exception {
        UUID idOutroMorador = inserirUsuario("outro@teste.com", "44444444444", "ATIVO");
        inserirPapel(idOutroMorador, "MORADOR");
        UUID idVinculoAlvo = vincular(idMorador, idUnidadeA101);
        UUID idVinculoOutro = vincular(idOutroMorador, idUnidadeA101);

        remover(idVinculoAlvo.toString(), "SINDICO")
                .andExpect(status().isOk());

        assertThat(vinculoExiste(idVinculoAlvo)).isFalse();
        assertThat(vinculoExiste(idVinculoOutro)).isTrue();
    }

    @Test
    @DisplayName("Morador não deve conseguir remover vínculo")
    void moradorNaoDeveRemoverVinculo() throws Exception {
        UUID idVinculo = vincular(idMorador, idUnidadeA101);

        remover(idVinculo.toString(), "MORADOR")
                .andExpect(status().isForbidden());

        assertThat(vinculoExiste(idVinculo)).isTrue();
    }

    @Test
    @DisplayName("Remoção sem autenticação deve ser rejeitada")
    void remocaoSemAutenticacaoDeveSerRejeitada() throws Exception {
        UUID idVinculo = vincular(idMorador, idUnidadeA101);

        mockMvc.perform(delete("/api/vinculos/" + idVinculo))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isIn(401, 403));

        assertThat(vinculoExiste(idVinculo)).isTrue();
    }

    @Test
    @DisplayName("Deve retornar 404 quando o vínculo não existir")
    void deveRetornar404QuandoVinculoNaoExistir() throws Exception {
        UUID idVinculo = vincular(idMorador, idUnidadeA101);

        remover(UUID.randomUUID().toString(), "SINDICO")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Usuário não foi encontrado."));

        assertThat(vinculoExiste(idVinculo)).isTrue();
    }

    @Test
    @DisplayName("Deve retornar 422 ao remover vínculo de usuário inativo")
    void deveRetornar422AoRemoverVinculoDeUsuarioInativo() throws Exception {
        UUID idInativo = inserirUsuario("inativo@teste.com", "22222222222", "INATIVO");
        inserirPapel(idInativo, "MORADOR");
        UUID idVinculo = vincular(idInativo, idUnidadeA101);

        remover(idVinculo.toString(), "SINDICO")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("usuário inativo")));

        assertThat(vinculoExiste(idVinculo)).isTrue();
    }

    @Test
    @DisplayName("Deve retornar 422 ao remover vínculo de unidade inadimplente")
    void deveRetornar422AoRemoverVinculoDeUnidadeInadimplente() throws Exception {
        UUID idVinculo = vincular(idMorador, idUnidadeA101);
        jdbc.update("UPDATE unidade_habitacional SET status_inadimplencia = 'INADIMPLENTE'::status_inadimplencia WHERE id_unidade = ?",
                idUnidadeA101);

        remover(idVinculo.toString(), "SINDICO")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("unidade habitacional inadimplente")));

        assertThat(vinculoExiste(idVinculo)).isTrue();
    }

    @Test
    @DisplayName("Inadimplência de outra unidade não deve impedir a remoção do vínculo")
    void inadimplenciaDeOutraUnidadeNaoDeveImpedirRemocao() throws Exception {
        UUID idVinculoA101 = vincular(idMorador, idUnidadeA101);
        UUID idVinculoA102 = vincular(idMorador, idUnidadeA102);
        jdbc.update("UPDATE unidade_habitacional SET status_inadimplencia = 'INADIMPLENTE'::status_inadimplencia WHERE id_unidade = ?",
                idUnidadeA102);

        remover(idVinculoA101.toString(), "SINDICO")
                .andExpect(status().isOk());

        assertThat(vinculoExiste(idVinculoA101)).isFalse();
        assertThat(vinculoExiste(idVinculoA102)).isTrue();
    }

    @Test
    @DisplayName("Deve retornar 400 quando o id do vínculo não for um UUID")
    void deveRetornar400QuandoIdNaoForUuid() throws Exception {
        remover("nao-e-uuid", "SINDICO")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Identificador inválido"));
    }

    // ---------- Auxiliares ----------

    private ResultActions adicionar(UUID idUsuario, UUID idUnidade, String papelLogado) throws Exception {
        return mockMvc.perform(post("/api/vinculos")
                .with(autenticacao.como(idLogado, papelLogado))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(idUsuario, idUnidade)));
    }

    private ResultActions enviar(String json) throws Exception {
        RequestPostProcessor auth = autenticacao.como(idLogado, "SINDICO");
        return mockMvc.perform(post("/api/vinculos")
                .with(auth)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String corpo(UUID idUsuario, UUID idUnidade) {
        return "{\"idUsuario\": \"" + idUsuario + "\", \"idUnidade\": \"" + idUnidade + "\"}";
    }

    private UUID inserirUsuario(String email, String cpf, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Usuário Teste', ?, ?, DATE '1990-01-01', 'hash', ?::status_usuario)
                """, id, email, cpf, status);
        return id;
    }

    private void inserirPapel(UUID idUsuario, String papel) {
        jdbc.update("INSERT INTO papel_usuario (id_papel, id_usuario, papel) VALUES (?, ?, ?::papel)",
                UUID.randomUUID(), idUsuario, papel);
    }

    private UUID inserirUnidade(String nome, String bloco) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, ?, ?, 'ATIVO'::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, id, nome, bloco);
        return id;
    }

    private UUID vincular(UUID idUsuario, UUID idUnidade) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                id, idUsuario, idUnidade);
        return id;
    }

    private ResultActions remover(String idVinculo, String papelLogado) throws Exception {
        return mockMvc.perform(delete("/api/vinculos/" + idVinculo)
                .with(autenticacao.como(idLogado, papelLogado)));
    }

    private boolean vinculoExiste(UUID idVinculo) {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM vinculo_habitacional WHERE id_vinculo = ?",
                Integer.class, idVinculo);
        return total != null && total > 0;
    }

    private List<UUID> unidadesVinculadas(UUID idUsuario) {
        return jdbc.queryForList("SELECT id_unidade FROM vinculo_habitacional WHERE id_usuario = ?",
                UUID.class, idUsuario);
    }
}
