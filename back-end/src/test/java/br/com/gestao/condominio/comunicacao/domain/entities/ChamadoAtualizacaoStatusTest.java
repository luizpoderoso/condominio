package br.com.gestao.condominio.comunicacao.domain.entities;

import br.com.gestao.condominio.comunicacao.ChamadoFabrica;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** feat: adicionar fluxo de atualização de status do chamado — regras da entidade. */
class ChamadoAtualizacaoStatusTest {

    private static final Instant AGORA = Instant.parse("2026-11-12T15:00:00Z");

    private Chamado novoChamado() {
        return ChamadoFabrica.aberto(ChamadoFabrica.unidade("101", "A"), "Vazamento", Instant.parse("2026-11-10T12:00:00Z"));
    }

    @Test
    void transicaoValidaTrocaOStatusEGravaHistorico() {
        Chamado chamado = novoChamado();

        chamado.atualizarStatus(StatusChamado.EM_ANDAMENTO, AGORA);

        assertThat(chamado.getStatus()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        assertThat(chamado.getHistorico()).hasSize(1);
        assertThat(chamado.getHistorico().get(0).getStatusRegistrado()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        assertThat(chamado.getHistorico().get(0).getDataAlteracao()).isEqualTo(AGORA);
    }

    @Test
    void pularEtapaEInvalidoENaoGravaHistorico() {
        Chamado chamado = novoChamado();

        assertThatThrownBy(() -> chamado.atualizarStatus(StatusChamado.FINALIZADO, AGORA))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(chamado.getStatus()).isEqualTo(StatusChamado.ABERTO);
        assertThat(chamado.getHistorico()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = StatusChamado.class, names = {"FINALIZADO", "CANCELADO"})
    void estadosFinaisNaoAceitamNenhumaTransicao(StatusChamado estadoFinal) {
        Chamado chamado = novoChamado();
        chamado.atualizarStatus(StatusChamado.EM_ANDAMENTO, AGORA);
        chamado.atualizarStatus(estadoFinal, AGORA);

        assertThat(chamado.getStatusDisponiveis()).isEmpty();
        for (StatusChamado destino : StatusChamado.values()) {
            assertThatThrownBy(() -> chamado.atualizarStatus(destino, AGORA))
                    .isInstanceOf(RegraDeNegocioException.class);
        }
    }
}
