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
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do caso de uso "Manter Espaços de Lazer": gravação, edição,
 * alteração de status e consulta (com a disponibilidade de turnos por data).
 * Usa Postgres real (Testcontainers) com o schema criado pelo Flyway.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class})
class ManterEspacosDeLazerControllerTest {

    private static final String BASE = "/api/espacos/espacos-de-lazer";
    private static final LocalDate DATA = LocalDate.now().plusDays(1);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    private final UUID usuarioId = UUID.randomUUID();
    private final UUID unidadeId = UUID.randomUUID();

    private final UUID salaoId = UUID.randomUUID();      // ativo
    private final UUID turnoManha = UUID.randomUUID();   // 08:00-12:00, reserva ATIVA em DATA
    private final UUID turnoTarde = UUID.randomUUID();   // 14:00-18:00, só reserva CANCELADA em DATA
    private final UUID turnoNoite = UUID.randomUUID();   // 19:00-22:00, sem reservas

    private final UUID quadraId = UUID.randomUUID();     // inativo
    private final UUID turnoQuadra = UUID.randomUUID();  // 09:00-10:00

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, usuario CASCADE");

        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, '101', 'A', 'ATIVO'::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, unidadeId);

        // inseridos fora de ordem para conferir a ordenação por nome e por horário
        inserirEspaco(salaoId, "Salão de Festas", 80, "ATIVO");
        inserirEspaco(quadraId, "Quadra", 20, "INATIVO");
        inserirTurno(turnoNoite, salaoId, "19:00", "22:00");
        inserirTurno(turnoManha, salaoId, "08:00", "12:00");
        inserirTurno(turnoTarde, salaoId, "14:00", "18:00");
        inserirTurno(turnoQuadra, quadraId, "09:00", "10:00");

        inserirReserva(turnoManha, DATA, "ATIVA");
        inserirReserva(turnoTarde, DATA, "CANCELADA");
    }

    @Nested
    class Listar {

        @Test
        void listaAtivosEInativosOrdenadosPorNomeComOsTurnos() throws Exception {
            listar("", "MORADOR")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", contains(quadraId.toString(), salaoId.toString())))
                    .andExpect(jsonPath("$.content[0].status").value("INATIVO"))
                    .andExpect(jsonPath("$.content[1].capacidadeMaxima").value(80))
                    .andExpect(jsonPath("$.content[1].turnos[*].id", contains(
                            turnoManha.toString(), turnoTarde.toString(), turnoNoite.toString())))
                    .andExpect(jsonPath("$.content[1].turnos[0].horarioInicio").value("08:00:00"));
        }

        @Test
        void filtraPorStatus() throws Exception {
            listar("?status=ATIVO", "PORTEIRO")
                    .andExpect(jsonPath("$.content[*].id", contains(salaoId.toString())));
        }

        @Test
        void buscaPorNomeSemDiferenciarMaiusculas() throws Exception {
            listar("?busca=QUAD", "SINDICO")
                    .andExpect(jsonPath("$.content[*].id", contains(quadraId.toString())));
        }

        @Test
        void buscaSemResultadoRetornaListaVazia() throws Exception {
            listar("?busca=piscina", "ADMINISTRADOR").andExpect(jsonPath("$.content", hasSize(0)));
        }

        @Test
        void paginaARespostaComOsTurnosDeCadaEspaco() throws Exception {
            listar("?page=1&size=1", "SINDICO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", contains(salaoId.toString())))
                    .andExpect(jsonPath("$.content[0].turnos", hasSize(3)))
                    .andExpect(jsonPath("$.totalElements").value(2))
                    .andExpect(jsonPath("$.totalPages").value(2));
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class Detalhar {

        @ParameterizedTest
        @ValueSource(strings = {"MORADOR", "PORTEIRO", "SINDICO", "ADMINISTRADOR"})
        void todosOsPerfisConsultamOsDetalhes(String papel) throws Exception {
            mockMvc.perform(get(BASE + "/{id}", salaoId).with(autenticacao.como(usuarioId, papel)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("Salão de Festas"))
                    .andExpect(jsonPath("$.status").value("ATIVO"))
                    .andExpect(jsonPath("$.turnos", hasSize(3)));
        }

        @Test
        void espacoInexistenteRetorna404() throws Exception {
            mockMvc.perform(get(BASE + "/{id}", UUID.randomUUID()).with(autenticacao.como(usuarioId, "MORADOR")))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class Disponibilidade {

        @Test
        void turnoComReservaAtivaFicaOcupadoEReservaCanceladaNaoOcupa() throws Exception {
            disponibilidade(salaoId, DATA)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(
                            turnoManha.toString(), turnoTarde.toString(), turnoNoite.toString())))
                    .andExpect(jsonPath("$[*].disponivel", contains(false, true, true)));
        }

        @Test
        void emOutraDataTodosOsTurnosEstaoLivres() throws Exception {
            disponibilidade(salaoId, DATA.plusDays(1))
                    .andExpect(jsonPath("$[*].disponivel", contains(true, true, true)));
        }

        @Test
        void semDataRetorna400() throws Exception {
            mockMvc.perform(get(BASE + "/{id}/disponibilidade", salaoId).with(autenticacao.como(usuarioId, "MORADOR")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void espacoInexistenteRetorna404() throws Exception {
            disponibilidade(UUID.randomUUID(), DATA).andExpect(status().isNotFound());
        }
    }

    @Nested
    class Cadastrar {

        @ParameterizedTest
        @ValueSource(strings = {"SINDICO", "ADMINISTRADOR"})
        void cadastroValidoRetorna201AtivoComOsTurnos(String papel) throws Exception {
            cadastrar(papel, corpo("  Piscina  ", 30, turno(null, "13:00", "17:00"), turno(null, "08:00", "12:00")))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNotEmpty())
                    .andExpect(jsonPath("$.nome").value("Piscina"))
                    .andExpect(jsonPath("$.capacidadeMaxima").value(30))
                    .andExpect(jsonPath("$.status").value("ATIVO"))
                    .andExpect(jsonPath("$.turnos[*].horarioInicio", contains("08:00:00", "13:00:00")))
                    .andExpect(jsonPath("$.turnos[0].id").isNotEmpty());

            Integer turnos = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM turno t JOIN espaco_de_lazer e ON e.id_espaco = t.id_espaco
                    WHERE e.nome = 'Piscina' AND e.status = 'ATIVO'::status_atividade
                    """, Integer.class);
            assertThat(turnos).isEqualTo(2);
        }

        @Test
        void nomeDuplicadoSemDiferenciarMaiusculasRetorna409() throws Exception {
            cadastrar("SINDICO", corpo("quadra", 10, turno(null, "08:00", "09:00")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("Já existe um espaço de lazer com este nome")));
            assertThat(totalEspacos()).isEqualTo(2);
        }

        @Test
        void turnosSobrepostosRetornam422() throws Exception {
            cadastrar("SINDICO", corpo("Piscina", 30, turno(null, "08:00", "12:00"), turno(null, "11:00", "13:00")))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail").value(containsString("se sobrepõem")));
            assertThat(totalEspacos()).isEqualTo(2);
        }

        @Test
        void turnoQueTerminaAntesDeComecarRetorna422() throws Exception {
            cadastrar("SINDICO", corpo("Piscina", 30, turno(null, "12:00", "08:00")))
                    .andExpect(status().isUnprocessableContent());
        }

        @Test
        void semTurnosRetorna400() throws Exception {
            cadastrar("SINDICO", corpo("Piscina", 30))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("ao menos um turno")));
        }

        @Test
        void capacidadeZeroRetorna400() throws Exception {
            cadastrar("SINDICO", corpo("Piscina", 0, turno(null, "08:00", "12:00")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void nomeEmBrancoRetorna400() throws Exception {
            cadastrar("SINDICO", corpo(" ", 30, turno(null, "08:00", "12:00")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void nomeComMaisDe50CaracteresRetorna400() throws Exception {
            cadastrar("SINDICO", corpo("x".repeat(51), 30, turno(null, "08:00", "12:00")))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void turnoSemHorarioRetorna400() throws Exception {
            cadastrar("SINDICO", """
                    {"nome": "Piscina", "capacidadeMaxima": 30, "turnos": [{"horarioInicio": "08:00"}]}
                    """).andExpect(status().isBadRequest());
        }

        @ParameterizedTest
        @ValueSource(strings = {"MORADOR", "PORTEIRO"})
        void outrosPerfisRecebem403(String papel) throws Exception {
            cadastrar(papel, corpo("Piscina", 30, turno(null, "08:00", "12:00")))
                    .andExpect(status().isForbidden());
            assertThat(totalEspacos()).isEqualTo(2);
        }
    }

    @Nested
    class Editar {

        @Test
        void alteraNomeECapacidadeMantendoOsTurnos() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão Principal", 100, turnosAtuaisDoSalao()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nome").value("Salão Principal"))
                    .andExpect(jsonPath("$.capacidadeMaxima").value(100))
                    .andExpect(jsonPath("$.turnos", hasSize(3)));

            assertThat(jdbc.queryForObject("SELECT nome FROM espaco_de_lazer WHERE id_espaco = ?", String.class, salaoId))
                    .isEqualTo("Salão Principal");
        }

        @Test
        void manterOProprioNomeNaoContaComoDuplicidade() throws Exception {
            editar(salaoId, "ADMINISTRADOR", corpo("SALÃO DE FESTAS", 80, turnosAtuaisDoSalao()))
                    .andExpect(status().isOk());
        }

        @Test
        void adicionaNovoTurno() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "08:00", "12:00"), turno(turnoTarde, "14:00", "18:00"),
                    turno(turnoNoite, "19:00", "22:00"), turno(null, "22:00", "23:30")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.turnos", hasSize(4)))
                    .andExpect(jsonPath("$.turnos[3].id").isNotEmpty())
                    .andExpect(jsonPath("$.turnos[3].horarioInicio").value("22:00:00"));
            assertThat(turnosDoSalao()).isEqualTo(4);
        }

        @Test
        void removeEAlteraTurnoSemReservas() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "08:00", "12:00"), turno(turnoTarde, "14:00", "18:00")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.turnos", hasSize(2)));
            assertThat(turnosDoSalao()).isEqualTo(2);

            UUID novoTurno = UUID.randomUUID();
            inserirTurno(novoTurno, salaoId, "19:00", "21:00");
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "08:00", "12:00"), turno(turnoTarde, "14:00", "18:00"), turno(novoTurno, "20:00", "23:00")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.turnos[2].horarioInicio").value("20:00:00"));
        }

        @Test
        void removerTurnoComReservaAtivaRetorna409() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoTarde, "14:00", "18:00"), turno(turnoNoite, "19:00", "22:00")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("das 08:00 às 12:00 possui reservas")));
            assertThat(turnosDoSalao()).isEqualTo(3);
        }

        @Test
        void removerTurnoComReservaCanceladaTambemRetorna409() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "08:00", "12:00"), turno(turnoNoite, "19:00", "22:00")))
                    .andExpect(status().isConflict());
        }

        @Test
        void alterarHorarioDeTurnoComReservaRetorna409() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "09:00", "12:00"), turno(turnoTarde, "14:00", "18:00"), turno(turnoNoite, "19:00", "22:00")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("não pode ter o horário alterado")));
        }

        @Test
        void conflitoNaoAlteraNadaDoEspaco() throws Exception {
            editar(salaoId, "SINDICO", corpo("Outro Nome", 5, turno(turnoNoite, "19:00", "22:00")))
                    .andExpect(status().isConflict());
            assertThat(jdbc.queryForObject("SELECT nome FROM espaco_de_lazer WHERE id_espaco = ?", String.class, salaoId))
                    .isEqualTo("Salão de Festas");
        }

        @Test
        void turnoDeOutroEspacoRetorna422() throws Exception {
            editar(salaoId, "SINDICO", corpo("Salão de Festas", 80,
                    turno(turnoManha, "08:00", "12:00"), turno(turnoTarde, "14:00", "18:00"),
                    turno(turnoNoite, "19:00", "22:00"), turno(turnoQuadra, "06:00", "07:00")))
                    .andExpect(status().isUnprocessableContent());
        }

        @Test
        void nomeDeOutroEspacoRetorna409() throws Exception {
            editar(salaoId, "SINDICO", corpo("Quadra", 80, turnosAtuaisDoSalao()))
                    .andExpect(status().isConflict());
        }

        @Test
        void espacoInexistenteRetorna404() throws Exception {
            editar(UUID.randomUUID(), "SINDICO", corpo("Piscina", 30, turno(null, "08:00", "12:00")))
                    .andExpect(status().isNotFound());
        }

        @ParameterizedTest
        @ValueSource(strings = {"MORADOR", "PORTEIRO"})
        void outrosPerfisRecebem403(String papel) throws Exception {
            editar(salaoId, papel, corpo("Salão Principal", 100, turnosAtuaisDoSalao()))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    class AlterarStatus {

        @Test
        void inativarComReservaAtivaFuturaRetorna409() throws Exception {
            alterar(salaoId, "inativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("possui reservas ativas a partir de hoje")));
            assertThat(statusNoBanco(salaoId)).isEqualTo("ATIVO");
        }

        @Test
        void inativarComReservaAtivaHojeRetorna409() throws Exception {
            moverReservasAtivasPara(LocalDate.now(clock));

            alterar(salaoId, "inativacao", "SINDICO").andExpect(status().isConflict());
            assertThat(statusNoBanco(salaoId)).isEqualTo("ATIVO");
        }

        @Test
        void inativarComReservaFuturaCanceladaRetorna200() throws Exception {
            jdbc.update("UPDATE reserva SET status = 'CANCELADA'::status_reserva WHERE id_espaco = ?", salaoId);

            alterar(salaoId, "inativacao", "SINDICO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("INATIVO"));
            assertThat(statusNoBanco(salaoId)).isEqualTo("INATIVO");
        }

        @Test
        void inativarComReservaAtivaNoPassadoRetorna200() throws Exception {
            moverReservasAtivasPara(LocalDate.now(clock).minusDays(1));

            alterar(salaoId, "inativacao", "ADMINISTRADOR").andExpect(status().isOk());
            assertThat(statusNoBanco(salaoId)).isEqualTo("INATIVO");
        }

        @Test
        void reativarEspacoInativo() throws Exception {
            alterar(quadraId, "ativacao", "ADMINISTRADOR")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ATIVO"));
            assertThat(statusNoBanco(quadraId)).isEqualTo("ATIVO");
        }

        @Test
        void inativarEspacoJaInativoRetorna409() throws Exception {
            alterar(quadraId, "inativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("já está inativo")));
        }

        @Test
        void ativarEspacoJaAtivoRetorna409() throws Exception {
            alterar(salaoId, "ativacao", "SINDICO")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value(containsString("já está ativo")));
        }

        @Test
        void espacoInexistenteRetorna404() throws Exception {
            alterar(UUID.randomUUID(), "inativacao", "SINDICO").andExpect(status().isNotFound());
        }

        @ParameterizedTest
        @ValueSource(strings = {"MORADOR", "PORTEIRO"})
        void outrosPerfisRecebem403(String papel) throws Exception {
            alterar(salaoId, "inativacao", papel).andExpect(status().isForbidden());
            assertThat(statusNoBanco(salaoId)).isEqualTo("ATIVO");
        }
    }

    // ---------------------------------------------------------------- auxiliares

    private ResultActions listar(String consulta, String papel) throws Exception {
        return mockMvc.perform(get(BASE + consulta).with(autenticacao.como(usuarioId, papel)));
    }

    private ResultActions disponibilidade(UUID idEspaco, LocalDate data) throws Exception {
        return mockMvc.perform(get(BASE + "/{id}/disponibilidade", idEspaco)
                .param("data", data.toString())
                .with(autenticacao.como(usuarioId, "MORADOR")));
    }

    private ResultActions cadastrar(String papel, String corpo) throws Exception {
        return mockMvc.perform(post(BASE)
                .with(autenticacao.como(usuarioId, papel))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions editar(UUID idEspaco, String papel, String corpo) throws Exception {
        return mockMvc.perform(put(BASE + "/{id}", idEspaco)
                .with(autenticacao.como(usuarioId, papel))
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private ResultActions alterar(UUID idEspaco, String operacao, String papel) throws Exception {
        return mockMvc.perform(post(BASE + "/{id}/" + operacao, idEspaco)
                .with(autenticacao.como(usuarioId, papel)));
    }

    private static String corpo(String nome, int capacidade, String... turnos) {
        return """
                {"nome": "%s", "capacidadeMaxima": %d, "turnos": [%s]}
                """.formatted(nome, capacidade, String.join(",", turnos));
    }

    private static String corpo(String nome, int capacidade, List<String> turnos) {
        return corpo(nome, capacidade, turnos.toArray(String[]::new));
    }

    private static String turno(UUID id, String inicio, String termino) {
        String campoId = id == null ? "" : "\"id\": \"%s\", ".formatted(id);
        return "{%s\"horarioInicio\": \"%s\", \"horarioTermino\": \"%s\"}".formatted(campoId, inicio, termino);
    }

    private List<String> turnosAtuaisDoSalao() {
        return List.of(turno(turnoManha, "08:00", "12:00"), turno(turnoTarde, "14:00", "18:00"), turno(turnoNoite, "19:00", "22:00"));
    }

    private void inserirEspaco(UUID id, String nome, int capacidade, String status) {
        jdbc.update("""
                INSERT INTO espaco_de_lazer (id_espaco, nome, capacidade_maxima, status)
                VALUES (?, ?, ?, ?::status_atividade)
                """, id, nome, capacidade, status);
    }

    private void inserirTurno(UUID id, UUID idEspaco, String inicio, String termino) {
        jdbc.update("""
                INSERT INTO turno (id_turno, id_espaco, horario_inicio, horario_termino)
                VALUES (?, ?, ?::time, ?::time)
                """, id, idEspaco, inicio, termino);
    }

    private void inserirReserva(UUID idTurno, LocalDate data, String status) {
        jdbc.update("""
                INSERT INTO reserva (id_reserva, id_espaco, id_turno, id_unidade, data_reserva, status)
                VALUES (?, ?, ?, ?, ?, ?::status_reserva)
                """, UUID.randomUUID(), salaoId, idTurno, unidadeId, data, status);
    }

    private void moverReservasAtivasPara(LocalDate data) {
        jdbc.update("UPDATE reserva SET data_reserva = ? WHERE id_espaco = ? AND status = 'ATIVA'::status_reserva", data, salaoId);
    }

    private String statusNoBanco(UUID id) {
        return jdbc.queryForObject("SELECT status::text FROM espaco_de_lazer WHERE id_espaco = ?", String.class, id);
    }

    private int totalEspacos() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM espaco_de_lazer", Integer.class);
    }

    private int turnosDoSalao() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM turno WHERE id_espaco = ?", Integer.class, salaoId);
    }
}
