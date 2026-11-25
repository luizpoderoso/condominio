package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.espacos.domain.enums.StatusReserva;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de domínio do cancelamento de reserva. */
class ReservaTest {

    private static final LocalDate DATA = LocalDate.of(2026, 11, 11);

    private Reserva reserva;

    @BeforeEach
    void criarReserva() {
        Turno turno = new Turno();
        turno.setHorarioInicio(LocalTime.of(11, 0));
        turno.setHorarioTermino(LocalTime.of(12, 0));

        reserva = new Reserva();
        reserva.setTurno(turno);
        reserva.setDataReserva(DATA);
        reserva.setStatus(StatusReserva.ATIVA);
    }

    @Test
    void inicioCombinaDataDaReservaComInicioDoTurno() {
        assertThat(reserva.getInicio()).isEqualTo(LocalDateTime.of(2026, 11, 11, 11, 0));
    }

    @Test
    void permiteReservarAteOInstanteAnteriorAoInicio() {
        assertThatCode(() -> reserva.garantirQueAindaNaoComecou(reserva.getInicio().minusSeconds(1)))
                .doesNotThrowAnyException();
    }

    @Test
    void naoPermiteReservarTurnoQueJaComecou() {
        for (LocalDateTime agora : new LocalDateTime[]{reserva.getInicio(), reserva.getInicio().plusMinutes(30)}) {
            assertThatThrownBy(() -> reserva.garantirQueAindaNaoComecou(agora))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("já começou");
        }
    }

    @Test
    void permiteCancelarComMaisDeUmaHoraDeAntecedencia() {
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 11, 9, 0))).isTrue();
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 10, 23, 0))).isTrue();
    }

    @Test
    void permiteCancelarComExatamenteUmaHoraDeAntecedencia() {
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 11, 10, 0))).isTrue();
    }

    @Test
    void bloqueiaCancelamentoComMenosDeUmaHoraDeAntecedencia() {
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 11, 10, 0, 1))).isFalse();
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 11, 10, 30))).isFalse();
    }

    @Test
    void bloqueiaCancelamentoDeReservaQueJaComecouOuPassou() {
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 11, 11, 30))).isFalse();
        assertThat(reserva.validarPrazoCancelamento(LocalDateTime.of(2026, 11, 12, 9, 0))).isFalse();
    }

    private static final LocalDateTime DENTRO_DO_PRAZO = LocalDateTime.of(2026, 11, 11, 9, 0);

    @Test
    void cancelarAlteraStatusParaCancelada() {
        reserva.cancelar(DENTRO_DO_PRAZO);

        assertThat(reserva.getStatus()).isEqualTo(StatusReserva.CANCELADA);
        assertThat(reserva.estaAtiva()).isFalse();
    }

    @Test
    void naoCancelaReservaJaCancelada() {
        reserva.cancelar(DENTRO_DO_PRAZO);

        assertThatThrownBy(() -> reserva.cancelar(DENTRO_DO_PRAZO))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("já está cancelada");
    }

    @Test
    void naoCancelaForaDoPrazoEMantemAReservaAtiva() {
        assertThatThrownBy(() -> reserva.cancelar(LocalDateTime.of(2026, 11, 11, 10, 30)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessageContaining("prazo para cancelamento expirou");

        assertThat(reserva.estaAtiva()).isTrue();
    }
}
