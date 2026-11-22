package br.com.gestao.condominio.core.config;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Toda regra que depende de "hoje" segue o Clock do condomínio, não o relógio nem o fuso da JVM.
 * O relógio está em 10/03/2026 às 22h em São Paulo, quando em UTC já é dia 11.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class,
        DataDeHojeNoFusoDoCondominioTest.RelogioFixo.class})
class DataDeHojeNoFusoDoCondominioTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 3, 10);
    private static final LocalDate FAZ_18_HOJE = HOJE.minusYears(18);
    private static final LocalDate FAZ_18_AMANHA = FAZ_18_HOJE.plusDays(1);
    private static final String SENHA = "senha12345";

    @TestConfiguration
    static class RelogioFixo {
        @Bean
        @Primary
        Clock relogioAsDezDaNoite() {
            return Clock.fixed(Instant.parse("2026-03-11T01:00:00Z"), ZoneId.of("America/Sao_Paulo"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PasswordEncoder encoder;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    private final UUID moradorId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();
    private final UUID unidadeId = UUID.randomUUID();
    private final UUID espacoId = UUID.randomUUID();
    private final UUID turnoId = UUID.randomUUID();

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE reserva, turno, vinculo_habitacional, espaco_de_lazer, unidade_habitacional, usuario CASCADE");
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Morador Teste', 'morador@teste.com', '11111111111', DATE '1990-01-01', ?, 'ATIVO'::status_usuario)
                """, moradorId, encoder.encode(SENHA));
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, '101', 'A', 'ATIVO'::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, unidadeId);
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                UUID.randomUUID(), moradorId, unidadeId);
        jdbc.update("""
                INSERT INTO espaco_de_lazer (id_espaco, nome, capacidade_maxima, status)
                VALUES (?, 'Salão', 50, 'ATIVO'::status_atividade)
                """, espacoId);
        jdbc.update("""
                INSERT INTO turno (id_turno, id_espaco, horario_inicio, horario_termino)
                VALUES (?, ?, TIME '23:00', TIME '23:59')
                """, turnoId, espacoId);
    }

    @Test
    void aceitaReservaParaHojeAindaQueEmUtcJaSejaAmanha() throws Exception {
        reservar(HOJE).andExpect(status().isCreated());
    }

    @Test
    void recusaReservaParaOntem() throws Exception {
        reservar(HOJE.minusDays(1)).andExpect(status().isBadRequest());
    }

    @Test
    void naoInativaEspacoComReservaParaHoje() throws Exception {
        inserirReserva(HOJE);
        comoAdmin(post("/api/espacos/espacos-de-lazer/{id}/inativacao", espacoId)).andExpect(status().isConflict());
    }

    @Test
    void naoInativaUnidadeComReservaParaHoje() throws Exception {
        inserirReserva(HOJE);
        comoAdmin(post("/api/espacos/unidades/{id}/inativacao", unidadeId)).andExpect(status().isConflict());
    }

    @Test
    void validacaoRecusaNascimentoQueNaoEstaNoPassado() throws Exception {
        cadastrar(HOJE).andExpect(status().isBadRequest());
    }

    @Test
    void cadastraQuemFaz18AnosHoje() throws Exception {
        cadastrar(FAZ_18_HOJE).andExpect(status().isCreated());
    }

    @Test
    void naoCadastraQuemFaz18AnosAmanha() throws Exception {
        cadastrar(FAZ_18_AMANHA).andExpect(status().isUnprocessableContent());
    }

    @Test
    void administradorNaoAlteraNascimentoParaQuemFaz18AnosAmanha() throws Exception {
        comoAdmin(patch("/api/usuarios/{id}", moradorId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"dataNascimento": "%s"}
                        """.formatted(FAZ_18_AMANHA)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void usuarioNaoAlteraOProprioNascimentoParaQuemFaz18AnosAmanha() throws Exception {
        mockMvc.perform(patch("/api/perfil-usuario/meu-perfil")
                        .with(autenticacao.como(moradorId, "MORADOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"dataNascimento": "%s", "senhaAtual": "%s"}
                                """.formatted(FAZ_18_AMANHA, SENHA)))
                .andExpect(status().isUnprocessableContent());
    }

    private ResultActions reservar(LocalDate data) throws Exception {
        return mockMvc.perform(post("/api/espacos/{id}/reservas", espacoId)
                .with(autenticacao.como(moradorId, "MORADOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"data": "%s", "idTurno": "%s", "idUnidade": "%s"}
                        """.formatted(data, turnoId, unidadeId)));
    }

    private ResultActions cadastrar(LocalDate nascimento) throws Exception {
        return comoAdmin(post("/api/usuarios")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nomeCompleto": "Pessoa Nova", "email": "nova@teste.com", "cpf": "52998224725",
                         "dataNascimento": "%s", "senha": "%s"}
                        """.formatted(nascimento, SENHA)));
    }

    private ResultActions comoAdmin(MockHttpServletRequestBuilder requisicao) throws Exception {
        return mockMvc.perform(requisicao.with(autenticacao.como(adminId, "ADMINISTRADOR")));
    }

    private void inserirReserva(LocalDate data) {
        jdbc.update("""
                INSERT INTO reserva (id_reserva, id_espaco, id_turno, id_unidade, data_reserva, status)
                VALUES (?, ?, ?, ?, ?, 'ATIVA'::status_reserva)
                """, UUID.randomUUID(), espacoId, turnoId, unidadeId, data);
    }
}
