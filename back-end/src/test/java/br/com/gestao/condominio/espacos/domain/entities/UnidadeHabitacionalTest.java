package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de domínio de Manter Unidades Habitacionais. */
class UnidadeHabitacionalTest {

    @Test
    void cadastrarCriaUnidadeAtivaEAdimplente() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");

        assertThat(unidade.getNome()).isEqualTo("101");
        assertThat(unidade.getBloco()).isEqualTo("A");
        assertThat(unidade.getStatusAtividade()).isEqualTo(StatusAtividade.ATIVO);
        assertThat(unidade.getStatusInadimplencia()).isEqualTo(StatusInadimplencia.ADIMPLENTE);
        assertThat(unidade.estaAtiva()).isTrue();
    }

    @Test
    void inativarMudaStatusParaInativo() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");

        unidade.inativar(false);

        assertThat(unidade.getStatusAtividade()).isEqualTo(StatusAtividade.INATIVO);
        assertThat(unidade.estaAtiva()).isFalse();
    }

    @Test
    void ativarReativaUnidadeInativa() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.inativar(false);

        unidade.ativar();

        assertThat(unidade.getStatusAtividade()).isEqualTo(StatusAtividade.ATIVO);
    }

    @Test
    void inativarUnidadeJaInativaLancaConflito() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.inativar(false);

        assertThatThrownBy(() -> unidade.inativar(false))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("já está inativa");
    }

    @Test
    void inativarComReservasFuturasLancaConflito() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");

        assertThatThrownBy(() -> unidade.inativar(true))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("possui reservas ativas");
        assertThat(unidade.estaAtiva()).isTrue();
    }

    @Test
    void unidadeAtivaEAdimplentePodeReservar() {
        UnidadeHabitacional.cadastrar("101", "A").garantirQuePodeReservar(); // não lança
    }

    @Test
    void unidadeInativaNaoPodeReservar() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.inativar(false);

        assertThatThrownBy(unidade::garantirQuePodeReservar)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("unidade habitacional ativa");
    }

    @Test
    void unidadeInadimplenteNaoPodeReservar() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.setStatusInadimplencia(StatusInadimplencia.INADIMPLENTE);

        assertThatThrownBy(unidade::garantirQuePodeReservar)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Unidade com pendências financeiras");
    }

    @Test
    void ativarUnidadeJaAtivaLancaConflito() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");

        assertThatThrownBy(unidade::ativar)
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("já está ativa");
    }

    @Test
    void registrarInadimplenciaMudaStatusParaInadimplente() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");

        unidade.marcarComoInadimplente();

        assertThat(unidade.getStatusInadimplencia()).isEqualTo(StatusInadimplencia.INADIMPLENTE);
    }

    @Test
    void registrarAdimplenciaVoltaStatusParaAdimplente() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.marcarComoInadimplente();

        unidade.marcarComoAdimplente();

        assertThat(unidade.getStatusInadimplencia()).isEqualTo(StatusInadimplencia.ADIMPLENTE);
    }
}
