package br.com.gestao.condominio.espacos.application.controllers;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do caso de uso "Manter Unidades Habitacionais",
 * incluindo a consulta do Porteiro ("Visualizar Unidades Habitacionais").
 * Usa Postgres real (Testcontainers) com o schema criado pelo Flyway.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class})
class ManterUnidadesHabitacionaisControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID unidadeA101 = UUID.randomUUID(); // ativa, com 3 moradores vinculados
    private final UUID unidadeA102 = UUID.randomUUID(); // inativa, sem moradores
    private final UUID unidadeB101 = UUID.randomUUID(); // ativa, sem moradores

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, usuario CASCADE");

        // inseridas fora de ordem para conferir a ordenação por bloco e nome
        inserirUnidade(unidadeB101, "101", "B", "ATIVO");
        inserirUnidade(unidadeA102, "102", "A", "INATIVO");
        inserirUnidade(unidadeA101, "101", "A", "ATIVO");

        vincular(inserirUsuario("m1@teste.com", "11111111111", "ATIVO"), unidadeA101);
        vincular(inserirUsuario("m2@teste.com", "22222222222", "ATIVO"), unidadeA101);
        vincular(inserirUsuario("m3@teste.com", "33333333333", "INATIVO"), unidadeA101);
    }

    @Nested
    class ListarOpcoes {

        @Test
        void devolveTodasAsUnidadesSemPaginacaoOrdenadasPorBlocoENome() throws Exception {
            mockMvc.perform(get("/api/espacos/unidades/opcoes").with(autenticacao.como(usuarioId, "PORTEIRO")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(
                            unidadeA101.toString(), unidadeA102.toString(), unidadeB101.toString())))
                    .andExpect(jsonPath("$[0].nome").value("101"))
                    .andExpect(jsonPath("$[0].bloco").value("A"));
        }

        @Test
        void filtraPorStatus() throws Exception {
            mockMvc.perform(get("/api/espacos/unidades/opcoes").param("status", "ATIVO")
                            .with(autenticacao.como(usuarioId, "SINDICO")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(unidadeA101.toString(), unidadeB101.toString())));
        }

        @Test
        void moradorRecebe403() throws Exception {
            mockMvc.perform(get("/api/espacos/unidades/opcoes").with(autenticacao.como(usuarioId, "MORADOR")))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    class Listar {

        @Test
        void listaTodasOrdenadasPorBlocoENome() throws Exception {
            listar("")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", contains(
                            unidadeA101.toString(), unidadeA102.toString(), unidadeB101.toString())));
        }

        @Test
        void filtraPorStatus() throws Exception {
            listar("?status=INATIVO")
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].id").value(unidadeA102.toString()))
                    .andExpect(jsonPath("$.content[0].statusAtividade").value("INATIVO"));
        }

        @Test
        void buscaPorBlocoSemDiferenciarMaiusculas() throws Exception {
            listar("?busca=b")
                    .andExpect(jsonPath("$.content[*].id", contains(unidadeB101.toString())));
        }

        @Test
        void buscaPorNomeCombinadaComStatus() throws Exception {
            listar("?busca=101&status=ATIVO")
                    .andExpect(jsonPath("$.content[*].id", contains(unidadeA101.toString(), unidadeB101.toString())));
        }

        @Test
        void buscaSemResultadoRetornaListaVazia() throws Exception {
            listar("?busca=999").andExpect(jsonPath("$.content", hasSize(0)));
        }

        @Test
        void paginaARespostaMantendoAOrdemPorBlocoENome() throws Exception {
            listar("?page=1&size=2")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", contains(unidadeB101.toString())))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.number").value(1));
        }

        @Test
        void ignoraAOrdenacaoEnviadaPeloCliente() throws Exception {
            listar("?sort=bloco,desc")
                    .andExpect(jsonPath("$.content[*].id", contains(
                            unidadeA101.toString(), unidadeA102.toString(), unidadeB101.toString())));
        }

        @ParameterizedTest
        @ValueSource(strings = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
        void perfisAutorizadosConsultam(String papel) throws Exception {
            mockMvc.perform(get("/api/espacos/unidades").with(autenticacao.como(usuarioId, papel)))
                    .andExpect(status().isOk());
        }

        @Test
        void moradorRecebe403() throws Exception {
            mockMvc.perform(get("/api/espacos/unidades").with(autenticacao.como(usuarioId, "MORADOR")))
                    .andExpect(status().isForbidden());
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(get("/api/espacos/unidades")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class Detalhar {

        @Test
        void retornaOsDetalhesDaUnidade() throws Exception {
            detalhar(unidadeA101, "PORTEIRO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("101"))
                    .andExpect(jsonPath("$.bloco").value("A"))
                    .andExpect(jsonPath("$.statusAtividade").value("ATIVO"))
                    .andExpect(jsonPath("$.statusInadimplencia").value("ADIMPLENTE"));
        }

        @Test
        void unidadeInexistenteRetorna404() throws Exception {
            detalhar(UUID.randomUUID(), "SINDICO").andExpect(status().isNotFound());
        }

        @Test
        void moradorRecebe403() throws Exception {
            detalhar(unidadeA101, "MORADOR").andExpect(status().isForbidden());
        }
    }

    @Nested
    class Cadastrar {

        @ParameterizedTest
        @ValueSource(strings = {"SINDICO", "ADMINISTRADOR"})
        void cadastroValidoRetorna201AtivaEAdimplente(String papel) throws Exception {
            cadastrar(papel, "201", "B")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.nome").value("201"))
                    .andExpect(jsonPath("$.bloco").value("B"))
                    .andExpect(jsonPath("$.statusAtividade").value("ATIVO"))
                    .andExpect(jsonPath("$.statusInadimplencia").value("ADIMPLENTE"));

            Map<String, Object> gravada = jdbc.queryForMap(
                    "SELECT status_atividade::text AS atividade, status_inadimplencia::text AS inadimplencia FROM unidade_habitacional WHERE nome = '201' AND bloco = 'B'");
            assertThat(gravada).containsEntry("atividade", "ATIVO").containsEntry("inadimplencia", "ADIMPLENTE");
        }

        @Test
        void removeEspacosDasPontas() throws Exception {
            cadastrar("SINDICO", "  201 ", " B ")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.nome").value("201"))
                    .andExpect(jsonPath("$.bloco").value("B"));
        }

        @Test
        void mesmoNomeEmOutroBlocoEPermitido() throws Exception {
            cadastrar("SINDICO", "101", "C").andExpect(status().isCreated());
        }

        @Test
        void nomeEBlocoDuplicadosRetorna409() throws Exception {
            cadastrar("SINDICO", "101", "A")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("Já existe")));
        }

        @Test
        void duplicidadeIgnoraMaiusculasEMinusculas() throws Exception {
            inserirUnidade(UUID.randomUUID(), "Cob1", "Torre Sul", "ATIVO");

            cadastrar("SINDICO", "COB1", "torre sul").andExpect(status().isConflict());
        }

        @Test
        void unidadeInativaTambemContaParaDuplicidade() throws Exception {
            cadastrar("SINDICO", "102", "A").andExpect(status().isConflict());
        }

        @Test
        void camposEmBrancoRetornam400() throws Exception {
            cadastrar("SINDICO", " ", "")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("obrigatório")));
        }

        @Test
        void nomeComMaisDe10CaracteresRetorna400() throws Exception {
            cadastrar("SINDICO", "12345678901", "A")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("10 caracteres")));
        }

        @Test
        void blocoComMaisDe20CaracteresRetorna400() throws Exception {
            cadastrar("SINDICO", "101", "123456789012345678901")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("20 caracteres")));
        }

        @ParameterizedTest
        @ValueSource(strings = {"PORTEIRO", "MORADOR"})
        void outrosPerfisRecebem403(String papel) throws Exception {
            cadastrar(papel, "201", "B").andExpect(status().isForbidden());
            assertThat(totalUnidades()).isEqualTo(3);
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(post("/api/espacos/unidades")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":\"201\",\"bloco\":\"B\"}"))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class AlterarStatus {

        @Test
        void inativarUnidadeAtivaRetorna200() throws Exception {
            alterar(unidadeB101, "inativacao", "SINDICO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.statusAtividade").value("INATIVO"));
            assertThat(statusNoBanco(unidadeB101)).isEqualTo("INATIVO");
        }

        @Test
        void ativarUnidadeInativaRetorna200() throws Exception {
            alterar(unidadeA102, "ativacao", "ADMINISTRADOR")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.statusAtividade").value("ATIVO"));
            assertThat(statusNoBanco(unidadeA102)).isEqualTo("ATIVO");
        }

        @Test
        void inativarPreservaVinculosDosMoradores() throws Exception {
            alterar(unidadeA101, "inativacao", "SINDICO")
                    .andExpect(status().isOk());

            Integer vinculos = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM vinculo_habitacional WHERE id_unidade = ?", Integer.class, unidadeA101);
            assertThat(vinculos).isEqualTo(3);
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 1})
        void inativarComReservaAtivaDeHojeEmDianteRetorna409(int diasAPartirDeHoje) throws Exception {
            inserirReserva(unidadeB101, LocalDate.now(clock).plusDays(diasAPartirDeHoje), "ATIVA");

            alterar(unidadeB101, "inativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("possui reservas ativas a partir de hoje")));
            assertThat(statusNoBanco(unidadeB101)).isEqualTo("ATIVO");
        }

        @Test
        void inativarComReservaFuturaCanceladaRetorna200() throws Exception {
            inserirReserva(unidadeB101, LocalDate.now(clock).plusDays(1), "CANCELADA");

            alterar(unidadeB101, "inativacao", "SINDICO").andExpect(status().isOk());
            assertThat(statusNoBanco(unidadeB101)).isEqualTo("INATIVO");
        }

        @Test
        void inativarComReservaAtivaNoPassadoRetorna200() throws Exception {
            inserirReserva(unidadeB101, LocalDate.now(clock).minusDays(1), "ATIVA");

            alterar(unidadeB101, "inativacao", "ADMINISTRADOR").andExpect(status().isOk());
            assertThat(statusNoBanco(unidadeB101)).isEqualTo("INATIVO");
        }

        @Test
        void inativarUnidadeJaInativaRetorna409() throws Exception {
            alterar(unidadeA102, "inativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("já está inativa")));
        }

        @Test
        void ativarUnidadeJaAtivaRetorna409() throws Exception {
            alterar(unidadeA101, "ativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("já está ativa")));
        }

        @Test
        void unidadeInexistenteRetorna404() throws Exception {
            alterar(UUID.randomUUID(), "inativacao", "SINDICO").andExpect(status().isNotFound());
        }

        @ParameterizedTest
        @ValueSource(strings = {"PORTEIRO", "MORADOR"})
        void outrosPerfisRecebem403(String papel) throws Exception {
            alterar(unidadeA101, "inativacao", papel).andExpect(status().isForbidden());
            assertThat(statusNoBanco(unidadeA101)).isEqualTo("ATIVO");
        }
    }

    // ---------------------------------------------------------------- auxiliares

    private ResultActions listar(String consulta) throws Exception {
        return mockMvc.perform(get("/api/espacos/unidades" + consulta).with(autenticacao.como(usuarioId, "PORTEIRO")));
    }

    private ResultActions detalhar(UUID idUnidade, String papel) throws Exception {
        return mockMvc.perform(get("/api/espacos/unidades/{id}", idUnidade).with(autenticacao.como(usuarioId, papel)));
    }

    private ResultActions cadastrar(String papel, String nome, String bloco) throws Exception {
        return mockMvc.perform(post("/api/espacos/unidades")
                .with(autenticacao.como(usuarioId, papel))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"%s\",\"bloco\":\"%s\"}".formatted(nome, bloco)));
    }

    private ResultActions alterar(UUID idUnidade, String operacao, String papel) throws Exception {
        return mockMvc.perform(post("/api/espacos/unidades/{id}/" + operacao, idUnidade)
                .with(autenticacao.como(usuarioId, papel)));
    }

    private void inserirUnidade(UUID id, String nome, String bloco, String status) {
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, ?, ?, ?::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, id, nome, bloco, status);
    }

    private UUID inserirUsuario(String email, String cpf, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Morador', ?, ?, DATE '1990-01-01', 'hash', ?::status_usuario)
                """, id, email, cpf, status);
        return id;
    }

    private void vincular(UUID idUsuario, UUID idUnidade) {
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                UUID.randomUUID(), idUsuario, idUnidade);
    }

    /** Reserva da unidade num espaço e turno criados só para o teste. */
    private void inserirReserva(UUID idUnidade, LocalDate data, String status) {
        UUID idEspaco = UUID.randomUUID();
        UUID idTurno = UUID.randomUUID();
        jdbc.update("INSERT INTO espaco_de_lazer (id_espaco, nome, capacidade_maxima, status) VALUES (?, ?, 50, 'ATIVO'::status_atividade)",
                idEspaco, "Espaço " + idEspaco);
        jdbc.update("INSERT INTO turno (id_turno, id_espaco, horario_inicio, horario_termino) VALUES (?, ?, '08:00'::time, '12:00'::time)",
                idTurno, idEspaco);
        jdbc.update("""
                INSERT INTO reserva (id_reserva, id_espaco, id_turno, id_unidade, data_reserva, status)
                VALUES (?, ?, ?, ?, ?, ?::status_reserva)
                """, UUID.randomUUID(), idEspaco, idTurno, idUnidade, data, status);
    }

    private String statusNoBanco(UUID id) {
        return jdbc.queryForObject(
                "SELECT status_atividade::text FROM unidade_habitacional WHERE id_unidade = ?", String.class, id);
    }

    private int totalUnidades() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM unidade_habitacional", Integer.class);
    }
}
