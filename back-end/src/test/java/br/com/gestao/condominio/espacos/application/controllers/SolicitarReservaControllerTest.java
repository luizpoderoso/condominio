package br.com.gestao.condominio.espacos.application.controllers;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do caso de uso "Solicitar Reserva".
 * Usa Postgres real (Testcontainers) com o schema criado pelo Flyway.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class, SolicitarReservaControllerTest.RelogioFixo.class})
class SolicitarReservaControllerTest {

    private static final LocalDate AMANHA = LocalDate.now().plusDays(1);
    private static final LocalTime HORA_ATUAL = LocalTime.of(7, 0);

    // "Agora" é AMANHA às 07:00, antes dos turnos da massa de dados. O @FutureOrPresent segue o mesmo relógio.
    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioDeTeste() {
            ZoneId fuso = ZoneId.of("America/Sao_Paulo");
            return Clock.fixed(AMANHA.atTime(HORA_ATUAL).atZone(fuso).toInstant(), fuso);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    // Massa de dados
    private final UUID moradorId = UUID.randomUUID();
    private final UUID usuarioSemVinculoId = UUID.randomUUID();
    private final UUID unidadeAdimplenteId = UUID.randomUUID();
    private final UUID unidadeInadimplenteId = UUID.randomUUID();
    private final UUID salaoId = UUID.randomUUID();       // espaço ativo
    private final UUID quadraId = UUID.randomUUID();      // espaço inativo
    private final UUID turnoManhaId = UUID.randomUUID();  // turno do salão
    private final UUID turnoTardeId = UUID.randomUUID();  // turno do salão
    private final UUID turnoQuadraId = UUID.randomUUID(); // turno da quadra

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, usuario CASCADE");

        inserirUsuario(moradorId, "morador@teste.com", "11111111111");
        inserirUsuario(usuarioSemVinculoId, "sem.vinculo@teste.com", "22222222222");

        inserirUnidade(unidadeAdimplenteId, "101", "ADIMPLENTE");
        inserirUnidade(unidadeInadimplenteId, "102", "INADIMPLENTE");
        inserirVinculo(moradorId, unidadeAdimplenteId);
        inserirVinculo(moradorId, unidadeInadimplenteId);

        inserirEspaco(salaoId, "Salão de Festas", "ATIVO");
        inserirEspaco(quadraId, "Quadra", "INATIVO");
        inserirTurno(turnoManhaId, salaoId, "08:00", "12:00");
        inserirTurno(turnoTardeId, salaoId, "13:00", "18:00");
        inserirTurno(turnoQuadraId, quadraId, "08:00", "12:00");
    }

    @Nested
    class ListarEspacos {

        @Test
        void retornaApenasEspacosAtivos() throws Exception {
            mockMvc.perform(get("/api/espacos-de-lazer/ativos").with(autenticacao.como(moradorId, "MORADOR")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id").value(salaoId.toString()))
                    .andExpect(jsonPath("$[0].nome").value("Salão de Festas"))
                    .andExpect(jsonPath("$[0].capacidadeMaxima").value(50));
        }
    }

    @Nested
    class BuscarTurnosDisponiveis {

        @Test
        void semReservasRetornaTodosOsTurnosDoEspaco() throws Exception {
            buscarTurnos(salaoId)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", containsInAnyOrder(turnoManhaId.toString(), turnoTardeId.toString())));
        }

        @Test
        void naoRetornaTurnoComReservaAtiva() throws Exception {
            inserirReserva(turnoManhaId, AMANHA, "ATIVA");

            buscarTurnos(salaoId)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(turnoTardeId.toString())));
        }

        @Test
        void retornaTurnoCujaReservaFoiCancelada() throws Exception {
            inserirReserva(turnoManhaId, AMANHA, "CANCELADA");

            buscarTurnos(salaoId)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        void reservaEmOutraDataNaoOcupaOTurno() throws Exception {
            inserirReserva(turnoManhaId, AMANHA.plusDays(1), "ATIVA");

            buscarTurnos(salaoId)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));
        }

        @Test
        void espacoInexistenteRetorna404() throws Exception {
            buscarTurnos(UUID.randomUUID()).andExpect(status().isNotFound());
        }

        @Test
        void idQueNaoEUuidRetorna400() throws Exception {
            mockMvc.perform(get("/api/espacos-de-lazer/abc/turnos-disponiveis").param("data", AMANHA.toString()).with(autenticacao.como(moradorId, "MORADOR")))
                    .andExpect(status().isBadRequest());
        }

        private ResultActions buscarTurnos(UUID idEspaco) throws Exception {
            return mockMvc.perform(get("/api/espacos-de-lazer/{id}/turnos-disponiveis", idEspaco)
                    .param("data", AMANHA.toString())
                    .with(autenticacao.como(moradorId, "MORADOR")));
        }
    }

    @Nested
    class ListarUnidadesVinculadas {

        @Test
        void retornaAsUnidadesAtivasDoMoradorLogado() throws Exception {
            inserirUnidadeInativaVinculadaAoMorador();

            mockMvc.perform(get("/api/unidades/vinculadas").with(autenticacao.como(moradorId, "MORADOR")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", containsInAnyOrder(unidadeAdimplenteId.toString(), unidadeInadimplenteId.toString())))
                    .andExpect(jsonPath("$[0].nome").value("101"))
                    .andExpect(jsonPath("$[0].bloco").value("A"));
        }

        @Test
        void usuarioSemVinculoRecebeListaVazia() throws Exception {
            mockMvc.perform(get("/api/unidades/vinculadas").with(autenticacao.como(usuarioSemVinculoId, "MORADOR")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void perfilQueNaoEMoradorRetorna403() throws Exception {
            mockMvc.perform(get("/api/unidades/vinculadas").with(autenticacao.como(moradorId, "SINDICO")))
                    .andExpect(status().isForbidden());
        }

        private void inserirUnidadeInativaVinculadaAoMorador() {
            UUID idInativa = UUID.randomUUID();
            jdbc.update("""
                    INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                    VALUES (?, '999', 'Z', 'INATIVO'::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                    """, idInativa);
            inserirVinculo(moradorId, idInativa);
        }
    }

    @Nested
    class SolicitarReserva {

        @Test
        void reservaValidaRetorna201EGravaNoBanco() throws Exception {
            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.idReserva").isNotEmpty())
                    .andExpect(jsonPath("$.espacoNome").value("Salão de Festas"))
                    .andExpect(jsonPath("$.dataReserva").value(AMANHA.toString()))
                    .andExpect(jsonPath("$.status").value("ATIVA"));

            Integer total = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM reserva WHERE id_espaco = ? AND id_turno = ? AND id_unidade = ? AND data_reserva = ? AND status = 'ATIVA'",
                    Integer.class, salaoId, turnoManhaId, unidadeAdimplenteId, AMANHA);
            assertThat(total).isEqualTo(1);
        }

        @Test
        void turnoComReservaCanceladaPodeSerReservado() throws Exception {
            inserirReserva(turnoManhaId, AMANHA, "CANCELADA");

            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isCreated());
        }

        @Test
        void espacoInativoRetorna400() throws Exception {
            solicitar(quadraId, moradorId, corpo(AMANHA, turnoQuadraId, unidadeAdimplenteId))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void espacoInexistenteRetorna400() throws Exception {
            solicitar(UUID.randomUUID(), moradorId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void unidadeInexistenteRetorna403PorFaltaDeVinculo() throws Exception {
            // Conforme o diagrama: o vínculo é checado antes de carregar a unidade
            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, UUID.randomUUID()))
                    .andExpect(status().isForbidden());
        }

        @Test
        void usuarioSemVinculoComAUnidadeRetorna403() throws Exception {
            solicitar(salaoId, usuarioSemVinculoId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isForbidden());
            assertThat(totalReservas()).isZero();
        }

        @Test
        void unidadeInadimplenteRetorna422() throws Exception {
            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, unidadeInadimplenteId))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail").value("Unidade com pendências financeiras"));
            assertThat(totalReservas()).isZero();
        }

        @Test
        void unidadeInativaRetorna422() throws Exception {
            jdbc.update("UPDATE unidade_habitacional SET status_atividade = 'INATIVO'::status_atividade WHERE id_unidade = ?",
                    unidadeAdimplenteId);

            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail").value(containsString("unidade habitacional ativa")));
            assertThat(totalReservas()).isZero();
        }

        @Test
        void turnoDeOutroEspacoRetorna400() throws Exception {
            solicitar(salaoId, moradorId, corpo(AMANHA, turnoQuadraId, unidadeAdimplenteId))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void turnoJaReservadoRetorna409() throws Exception {
            inserirReserva(turnoManhaId, AMANHA, "ATIVA");

            solicitar(salaoId, moradorId, corpo(AMANHA, turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isConflict());
            assertThat(totalReservas()).isEqualTo(1);
        }

        @Test
        void dataNoPassadoRetorna400() throws Exception {
            solicitar(salaoId, moradorId, corpo(LocalDate.now().minusDays(1), turnoManhaId, unidadeAdimplenteId))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void turnoQueJaComecouRetorna422() throws Exception {
            UUID idTurno = UUID.randomUUID();
            inserirTurno(idTurno, salaoId, "06:00", "07:30");

            solicitar(salaoId, moradorId, corpo(AMANHA, idTurno, unidadeAdimplenteId))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail").value("Este turno já começou. Escolha outro turno ou outra data."));
            assertThat(totalReservas()).isZero();
        }

        @Test
        void turnoQueComecaNesteInstanteRetorna422() throws Exception {
            UUID idTurno = UUID.randomUUID();
            inserirTurno(idTurno, salaoId, "07:00", "07:30");

            solicitar(salaoId, moradorId, corpo(AMANHA, idTurno, unidadeAdimplenteId))
                    .andExpect(status().isUnprocessableContent());
            assertThat(totalReservas()).isZero();
        }

        @Test
        void turnoQueJaComecouHojePodeSerReservadoParaOutroDia() throws Exception {
            UUID idTurno = UUID.randomUUID();
            inserirTurno(idTurno, salaoId, "06:00", "07:30");

            solicitar(salaoId, moradorId, corpo(AMANHA.plusDays(1), idTurno, unidadeAdimplenteId))
                    .andExpect(status().isCreated());
        }

        @Test
        void camposObrigatoriosAusentesRetornam400() throws Exception {
            solicitar(salaoId, moradorId, "{}")
                    .andExpect(status().isBadRequest());
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(post("/api/espacos-de-lazer/{id}/reservas", salaoId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(AMANHA, turnoManhaId, unidadeAdimplenteId)))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void perfilQueNaoEMoradorRetorna403() throws Exception {
            mockMvc.perform(post("/api/espacos-de-lazer/{id}/reservas", salaoId)
                            .with(autenticacao.como(moradorId, "PORTEIRO"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(corpo(AMANHA, turnoManhaId, unidadeAdimplenteId)))
                    .andExpect(status().isForbidden());
            assertThat(totalReservas()).isZero();
        }

        private ResultActions solicitar(UUID idEspaco, UUID idUsuario, String corpo) throws Exception {
            return mockMvc.perform(post("/api/espacos-de-lazer/{id}/reservas", idEspaco)
                    .with(autenticacao.como(idUsuario, "MORADOR"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(corpo));
        }

        private String corpo(LocalDate data, UUID idTurno, UUID idUnidade) {
            return """
                    {"data": "%s", "idTurno": "%s", "idUnidade": "%s"}
                    """.formatted(data, idTurno, idUnidade);
        }

        private int totalReservas() {
            return jdbc.queryForObject("SELECT COUNT(*) FROM reserva", Integer.class);
        }
    }

    // --------- auxiliares ----------

    private void inserirUsuario(UUID id, String email, String cpf) {
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Usuário Teste', ?, ?, DATE '1990-01-01', 'hash', 'ATIVO'::status_usuario)
                """, id, email, cpf);
    }

    private void inserirUnidade(UUID id, String nome, String inadimplencia) {
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, ?, 'A', 'ATIVO'::status_atividade, ?::status_inadimplencia)
                """, id, nome, inadimplencia);
    }

    private void inserirVinculo(UUID idUsuario, UUID idUnidade) {
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                UUID.randomUUID(), idUsuario, idUnidade);
    }

    private void inserirEspaco(UUID id, String nome, String status) {
        jdbc.update("""
                INSERT INTO espaco_de_lazer (id_espaco, nome, capacidade_maxima, status)
                VALUES (?, ?, 50, ?::status_atividade)
                """, id, nome, status);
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
                """, UUID.randomUUID(), salaoId, idTurno, unidadeAdimplenteId, data, status);
    }
}
