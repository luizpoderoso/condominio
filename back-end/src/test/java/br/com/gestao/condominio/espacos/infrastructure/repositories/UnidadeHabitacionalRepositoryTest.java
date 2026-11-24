package br.com.gestao.condominio.espacos.infrastructure.repositories;

import br.com.gestao.condominio.TestcontainersConfiguration;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Consultas de unidades ativas e ocupadas, usadas na emissão de cobranças.
 * Usa Postgres real (Testcontainers) com o schema criado pelo Flyway.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UnidadeHabitacionalRepositoryTest {

    @Autowired
    private UnidadeHabitacionalRepository repositorio;

    @Autowired
    private JdbcTemplate jdbc;

    private final UUID ativaComDoisMoradores = UUID.randomUUID();
    private final UUID ativaComMoradorInativo = UUID.randomUUID();
    private final UUID inativaComMorador = UUID.randomUUID();
    private final UUID ativaSemMorador = UUID.randomUUID();

    @BeforeEach
    void prepararBanco() {
        jdbc.execute("TRUNCATE usuario, unidade_habitacional CASCADE");

        UUID moradorA = inserirUsuario("a@teste.com", "11111111111", "ATIVO");
        UUID moradorB = inserirUsuario("b@teste.com", "22222222222", "ATIVO");
        UUID moradorInativo = inserirUsuario("c@teste.com", "33333333333", "INATIVO");

        inserirUnidade(ativaComDoisMoradores, "101", "ATIVO");
        inserirUnidade(ativaComMoradorInativo, "102", "ATIVO");
        inserirUnidade(inativaComMorador, "103", "INATIVO");
        inserirUnidade(ativaSemMorador, "104", "ATIVO");

        // Dois moradores na mesma unidade: ela precisa aparecer e ser contada uma única vez
        inserirVinculo(moradorA, ativaComDoisMoradores);
        inserirVinculo(moradorB, ativaComDoisMoradores);
        inserirVinculo(moradorInativo, ativaComMoradorInativo);
        inserirVinculo(moradorA, inativaComMorador);
    }

    @Test
    void listaApenasUnidadesAtivasComMoradorAtivoSemRepetir() {
        assertThat(repositorio.findAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO))
                .extracting(UnidadeHabitacional::getId)
                .containsExactly(ativaComDoisMoradores);
    }

    @Test
    void contaApenasUnidadesAtivasComMoradorAtivoSemRepetir() {
        assertThat(repositorio.countAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO)).isEqualTo(1);
    }

    @Test
    void respeitaOsStatusInformados() {
        assertThat(repositorio.findAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.INATIVO))
                .extracting(UnidadeHabitacional::getId)
                .containsExactly(ativaComMoradorInativo);
        assertThat(repositorio.countAtivasEOcupadas(StatusAtividade.INATIVO, StatusUsuario.ATIVO)).isEqualTo(1);
    }

    // ---------- auxiliares de massa de dados ----------

    private UUID inserirUsuario(String email, String cpf, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO usuario (id_usuario, nome_completo, email, cpf, data_nascimento, senha, status)
                VALUES (?, 'Morador', ?, ?, DATE '1990-01-01', 'hash', ?::status_usuario)
                """, id, email, cpf, status);
        return id;
    }

    private void inserirUnidade(UUID id, String nome, String status) {
        jdbc.update("""
                INSERT INTO unidade_habitacional (id_unidade, nome, bloco, status_atividade, status_inadimplencia)
                VALUES (?, ?, 'A', ?::status_atividade, 'ADIMPLENTE'::status_inadimplencia)
                """, id, nome, status);
    }

    private void inserirVinculo(UUID idUsuario, UUID idUnidade) {
        jdbc.update("INSERT INTO vinculo_habitacional (id_vinculo, id_usuario, id_unidade) VALUES (?, ?, ?)",
                UUID.randomUUID(), idUsuario, idUnidade);
    }
}
