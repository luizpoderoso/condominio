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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração do caso de uso "Gerenciar Reservas".
 * Usa Postgres real (Testcontainers) e um relógio fixo em 11/11/2026 às 10:00 (America/Sao_Paulo).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class, GerenciarReservasControllerTest.RelogioFixo.class})
class GerenciarReservasControllerTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 11, 11, 10, 0);
    private static final LocalDate HOJE = AGORA.toLocalDate();

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioFixo() {
            return Clock.fixed(AGORA.atZone(FUSO).toInstant(), FUSO);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    // Usuários
    private final UUID moradorId = UUID.randomUUID();
    private final UUID vizinhoId = UUID.randomUUID();
    private final UUID porteiroId = UUID.randomUUID();

    // Unidades
    private final UUID unidade101Id = UUID.randomUUID(); // do morador
    private final UUID unidade202Id = UUID.randomUUID(); // do vizinho

    // Espaço e turnos
    private final UUID salaoId = UUID.randomUUID();
    private final UUID turnoManhaId = UUID.randomUUID();  // 08:00–12:00
    private final UUID turnoTardeId = UUID.randomUUID();  // 13:00–18:00
    private final UUID turno1030Id = UUID.randomUUID();   // 10:30–11:30 (começa em 30 min)
    private final UUID turno1100Id = UUID.randomUUID();   // 11:00–12:00 (começa em exatamente 1 h)

    // Reservas base
    private final UUID reservaDoMoradorId = UUID.randomUUID();           // 101, 12/11, manhã, ATIVA
    private final UUID reservaCanceladaDoMoradorId = UUID.randomUUID();  // 101, 20/11, tarde, CANCELADA
    private final UUID reservaDoVizinhoId = UUID.randomUUID();           // 202, 15/11, manhã, ATIVA

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, usuario CASCADE");

        inserirUsuario(moradorId, "morador@teste.com", "11111111111");
        inserirUsuario(vizinhoId, "vizinho@teste.com", "22222222222");
        inserirUsuario(porteiroId, "porteiro@teste.com", "33333333333");

        inserirUnidade(unidade101Id, "101");
        inserirUnidade(unidade202Id, "202");
        inserirVinculo(moradorId, unidade101Id);
        inserirVinculo(vizinhoId, unidade202Id);

        inserirEspaco(salaoId, "Salão de Festas");
        inserirTurno(turnoManhaId, "08:00", "12:00");
        inserirTurno(turnoTardeId, "13:00", "18:00");
        inserirTurno(turno1030Id, "10:30", "11:30");
        inserirTurno(turno1100Id, "11:00", "12:00");

        inserirReserva(reservaDoMoradorId, unidade101Id, turnoManhaId, LocalDate.of(2026, 11, 12), "ATIVA");
        inserirReserva(reservaCanceladaDoMoradorId, unidade101Id, turnoTardeId, LocalDate.of(2026, 11, 20), "CANCELADA");
        inserirReserva(reservaDoVizinhoId, unidade202Id, turnoManhaId, LocalDate.of(2026, 11, 15), "ATIVA");
    }

    @Nested
    class ListarReservas {

        @Test
        void moradorVeApenasAsReservasDasSuasUnidades() throws Exception {
            listar(moradorId, "MORADOR")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].idReserva", contains(
                            reservaCanceladaDoMoradorId.toString(), reservaDoMoradorId.toString())));
        }

        @Test
        void retornaOsDadosDaReserva() throws Exception {
            listar(moradorId, "MORADOR")
                    .andExpect(jsonPath("$.content[1].idEspaco").value(salaoId.toString()))
                    .andExpect(jsonPath("$.content[1].espacoNome").value("Salão de Festas"))
                    .andExpect(jsonPath("$.content[1].dataReserva").value("2026-11-12"))
                    .andExpect(jsonPath("$.content[1].horarioInicio").value("08:00:00"))
                    .andExpect(jsonPath("$.content[1].horarioTermino").value("12:00:00"))
                    .andExpect(jsonPath("$.content[1].idUnidade").value(unidade101Id.toString()))
                    .andExpect(jsonPath("$.content[1].unidadeNome").value("101"))
                    .andExpect(jsonPath("$.content[1].unidadeBloco").value("A"))
                    .andExpect(jsonPath("$.content[1].status").value("ATIVA"));
        }

        @Test
        void porteiroVeTodasAsReservasDaMaisRecenteParaAMaisAntiga() throws Exception {
            listar(porteiroId, "PORTEIRO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].idReserva", contains(
                            reservaCanceladaDoMoradorId.toString(),
                            reservaDoVizinhoId.toString(),
                            reservaDoMoradorId.toString())));
        }

        @Test
        void paginaARespostaMantendoAOrdemDaMaisRecente() throws Exception {
            mockMvc.perform(get("/api/espacos/reservas")
                            .with(autenticacao.como(porteiroId, "PORTEIRO"))
                            .param("page", "1")
                            .param("size", "2")
                            .param("sort", "dataReserva,asc"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].idReserva", contains(reservaDoMoradorId.toString())))
                    .andExpect(jsonPath("$.totalElements").value(3))
                    .andExpect(jsonPath("$.totalPages").value(2));
        }

        @Test
        void filtraPorUnidade() throws Exception {
            listar(porteiroId, "SINDICO", "idUnidade", unidade202Id.toString())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].idReserva", contains(reservaDoVizinhoId.toString())));
        }

        @Test
        void filtraPorPeriodoIncluindoOsLimites() throws Exception {
            mockMvc.perform(get("/api/espacos/reservas")
                            .with(autenticacao.como(porteiroId, "ADMINISTRADOR"))
                            .param("dataInicio", "2026-11-12")
                            .param("dataFim", "2026-11-15"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].idReserva", contains(
                            reservaDoVizinhoId.toString(), reservaDoMoradorId.toString())));
        }

        @Test
        void moradorNaoVeReservasDeUnidadeDeTerceirosMesmoFiltrando() throws Exception {
            listar(moradorId, "MORADOR", "idUnidade", unidade202Id.toString())
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(0)));
        }

        @Test
        void periodoInvalidoRetorna400() throws Exception {
            mockMvc.perform(get("/api/espacos/reservas")
                            .with(autenticacao.como(porteiroId, "PORTEIRO"))
                            .param("dataInicio", "2026-11-20")
                            .param("dataFim", "2026-11-10"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(get("/api/espacos/reservas")).andExpect(status().isUnauthorized());
        }

        @Test
        void tokenInvalidoRetorna401() throws Exception {
            mockMvc.perform(get("/api/espacos/reservas").with(autenticacao.comToken("token-falso")))
                    .andExpect(status().isUnauthorized());
        }

        private ResultActions listar(UUID idUsuario, String perfil, String... parametro) throws Exception {
            var requisicao = get("/api/espacos/reservas")
                    .with(autenticacao.como(idUsuario, perfil));
            if (parametro.length == 2) requisicao.param(parametro[0], parametro[1]);
            return mockMvc.perform(requisicao);
        }
    }

    @Nested
    class CancelarReserva {

        @Test
        void moradorCancelaReservaDaPropriaUnidadeELiberaOTurno() throws Exception {
            cancelar(reservaDoMoradorId, moradorId, "MORADOR")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.idReserva").value(reservaDoMoradorId.toString()))
                    .andExpect(jsonPath("$.status").value("CANCELADA"));

            assertThat(statusNoBanco(reservaDoMoradorId)).isEqualTo("CANCELADA");

            // O turno volta a ficar disponível para novas reservas
            mockMvc.perform(get("/api/espacos/{id}/turnos-disponiveis", salaoId).param("data", "2026-11-12").with(autenticacao.como(moradorId, "MORADOR")))
                    .andExpect(jsonPath("$[*].id", hasItem(turnoManhaId.toString())));
        }

        @Test
        void porteiroCancelaReservaDeQualquerUnidade() throws Exception {
            cancelar(reservaDoVizinhoId, porteiroId, "PORTEIRO")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELADA"));
        }

        @Test
        void sindicoEAdministradorTambemPodemCancelar() throws Exception {
            cancelar(reservaDoVizinhoId, porteiroId, "SINDICO").andExpect(status().isOk());
            cancelar(reservaDoMoradorId, porteiroId, "ADMINISTRADOR").andExpect(status().isOk());
        }

        @Test
        void moradorNaoCancelaReservaDeTerceirosRetorna403() throws Exception {
            cancelar(reservaDoVizinhoId, moradorId, "MORADOR")
                    .andExpect(status().isForbidden());

            assertThat(statusNoBanco(reservaDoVizinhoId)).isEqualTo("ATIVA");
        }

        @Test
        void reservaInexistenteRetorna404() throws Exception {
            cancelar(UUID.randomUUID(), porteiroId, "PORTEIRO")
                    .andExpect(status().isNotFound());
        }

        @Test
        void reservaJaCanceladaRetorna422() throws Exception {
            cancelar(reservaCanceladaDoMoradorId, moradorId, "MORADOR")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail", containsString("já está cancelada")));
        }

        @Test
        void menosDeUmaHoraDeAntecedenciaRetorna422() throws Exception {
            UUID reservaEmMeiaHora = UUID.randomUUID();
            inserirReserva(reservaEmMeiaHora, unidade101Id, turno1030Id, HOJE, "ATIVA");

            cancelar(reservaEmMeiaHora, moradorId, "MORADOR")
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.detail", containsString("1 hora de antecedência")));

            assertThat(statusNoBanco(reservaEmMeiaHora)).isEqualTo("ATIVA");
        }

        @Test
        void exatamenteUmaHoraDeAntecedenciaPermiteCancelar() throws Exception {
            UUID reservaEmUmaHora = UUID.randomUUID();
            inserirReserva(reservaEmUmaHora, unidade101Id, turno1100Id, HOJE, "ATIVA");

            cancelar(reservaEmUmaHora, moradorId, "MORADOR")
                    .andExpect(status().isOk());
        }

        @Test
        void prazoTambemValeParaPorteiro() throws Exception {
            UUID reservaEmMeiaHora = UUID.randomUUID();
            inserirReserva(reservaEmMeiaHora, unidade202Id, turno1030Id, HOJE, "ATIVA");

            cancelar(reservaEmMeiaHora, porteiroId, "PORTEIRO")
                    .andExpect(status().isUnprocessableContent());
        }

        @Test
        void reservaPassadaNaoPodeSerCancelada() throws Exception {
            UUID reservaDeOntem = UUID.randomUUID();
            inserirReserva(reservaDeOntem, unidade101Id, turnoTardeId, HOJE.minusDays(1), "ATIVA");

            cancelar(reservaDeOntem, moradorId, "MORADOR")
                    .andExpect(status().isUnprocessableContent());
        }

        @Test
        void semTokenRetorna401() throws Exception {
            mockMvc.perform(patch("/api/espacos/reservas/{id}/cancelar", reservaDoMoradorId))
                    .andExpect(status().isUnauthorized());
        }

        private ResultActions cancelar(UUID idReserva, UUID idUsuario, String perfil) throws Exception {
            return mockMvc.perform(patch("/api/espacos/reservas/{id}/cancelar", idReserva)
                    .with(autenticacao.como(idUsuario, perfil)));
        }

        private String statusNoBanco(UUID idReserva) {
            return jdbc.queryForObject("SELECT status::text FROM reserva WHERE id_reserva = ?", String.class, idReserva);
        }
    }

    // ---------- auxiliares de massa de dados ----------

    private void inserirUsuario(UUID id, String email, String cpf) {
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Usuário Teste', ?, ?, DATE '1990-01-01', 'hash', 'ATIVO'::status_usuario)
                """, id, email, cpf);
    }

    private void inserirUnidade(UUID id, String nome) {
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, ?, 'A', 'ATIVO'::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, id, nome);
    }

    private void inserirVinculo(UUID idUsuario, UUID idUnidade) {
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                UUID.randomUUID(), idUsuario, idUnidade);
    }

    private void inserirEspaco(UUID id, String nome) {
        jdbc.update("""
                INSERT INTO espaco_de_lazer (id_espaco, nome, capacidade_maxima, status)
                VALUES (?, ?, 50, 'ATIVO'::status_atividade)
                """, id, nome);
    }

    private void inserirTurno(UUID id, String inicio, String termino) {
        jdbc.update("""
                INSERT INTO turno (id_turno, id_espaco, horario_inicio, horario_termino)
                VALUES (?, ?, ?::time, ?::time)
                """, id, salaoId, inicio, termino);
    }

    private void inserirReserva(UUID id, UUID idUnidade, UUID idTurno, LocalDate data, String status) {
        jdbc.update("""
                INSERT INTO reserva (id_reserva, id_espaco, id_turno, id_unidade, data_reserva, status)
                VALUES (?, ?, ?, ?, ?, ?::status_reserva)
                """, id, salaoId, idTurno, idUnidade, data, status);
    }
}
