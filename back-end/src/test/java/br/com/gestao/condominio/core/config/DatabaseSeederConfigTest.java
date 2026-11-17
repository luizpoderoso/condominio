package br.com.gestao.condominio.core.config;

import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

/** Seeder de desenvolvimento: precisa poder rodar a cada inicialização, com o banco em qualquer estado. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DatabaseSeederConfigTest {

    private static final String VINCULOS_DO_ADMIN = """
            SELECT COUNT(*) FROM vinculo_habitacional v
            JOIN usuario u ON u.id_usuario = v.id_usuario
            JOIN unidade_habitacional h ON h.id_unidade = v.id_unidade
            WHERE u.email = 'admin@cond.com.br' AND h.nome = '101' AND h.bloco = 'A'
            """;

    @Autowired
    @Qualifier("initDatabase")
    private CommandLineRunner seeder;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void bancoVazio() {
        jdbc.execute("TRUNCATE usuario, unidade_habitacional CASCADE");
    }

    @Test
    void criaAdminUnidadeEVinculoNoBancoVazio() throws Exception {
        seeder.run();

        assertThat(jdbc.queryForObject(VINCULOS_DO_ADMIN, Integer.class)).isEqualTo(1);
    }

    @Test
    void recriaOVinculoQuandoAUnidadeJaExisteSemOAdmin() throws Exception {
        seeder.run();
        jdbc.execute("DELETE FROM vinculo_habitacional");

        // A unidade já existe: a lista de vínculos vem do banco e precisa de sessão aberta para ser alterada
        assertThatNoException().isThrownBy(seeder::run);
        assertThat(jdbc.queryForObject(VINCULOS_DO_ADMIN, Integer.class)).isEqualTo(1);
    }

    @Test
    void naoDuplicaNadaAoRodarDeNovo() throws Exception {
        seeder.run();
        seeder.run();

        assertThat(jdbc.queryForObject(VINCULOS_DO_ADMIN, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE email = 'admin@cond.com.br'", Integer.class)).isEqualTo(1);
    }
}
