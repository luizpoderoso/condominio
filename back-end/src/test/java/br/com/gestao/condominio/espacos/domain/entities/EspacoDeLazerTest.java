package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer.DadosTurno;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras de domínio de Manter Espaços de Lazer. */
class EspacoDeLazerTest {

    private static DadosTurno novo(String inicio, String termino) {
        return new DadosTurno(null, LocalTime.parse(inicio), LocalTime.parse(termino));
    }

    private static DadosTurno existente(Turno turno, String inicio, String termino) {
        return new DadosTurno(turno.getId(), LocalTime.parse(inicio), LocalTime.parse(termino));
    }

    @Nested
    class Cadastrar {

        @Test
        void criaEspacoAtivoComOsTurnos() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80,
                    List.of(novo("14:00", "18:00"), novo("08:00", "12:00")));

            assertThat(espaco.getNome()).isEqualTo("Salão");
            assertThat(espaco.getCapacidadeMaxima()).isEqualTo(80);
            assertThat(espaco.getStatus()).isEqualTo(StatusAtividade.ATIVO);
            assertThat(espaco.getTurnosOrdenados())
                    .extracting(Turno::getHorarioInicio)
                    .containsExactly(LocalTime.of(8, 0), LocalTime.of(14, 0));
            assertThat(espaco.getTurnos()).allMatch(turno -> turno.getEspaco() == espaco);
        }

        @Test
        void turnosEncostadosSaoPermitidos() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80,
                    List.of(novo("08:00", "12:00"), novo("12:00", "18:00")));

            assertThat(espaco.getTurnos()).hasSize(2);
        }

        @Test
        void semTurnosLancaRegraDeNegocio() {
            assertThatThrownBy(() -> EspacoDeLazer.cadastrar("Salão", 80, List.of()))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("ao menos um turno");
        }

        @Test
        void turnoQueTerminaAntesDeComecarLancaRegraDeNegocio() {
            assertThatThrownBy(() -> EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("12:00", "08:00"))))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("deve começar antes de terminar");
        }

        @Test
        void turnoComInicioIgualAoTerminoLancaRegraDeNegocio() {
            assertThatThrownBy(() -> EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "08:00"))))
                    .isInstanceOf(RegraDeNegocioException.class);
        }

        @Test
        void turnosSobrepostosLancamRegraDeNegocio() {
            assertThatThrownBy(() -> EspacoDeLazer.cadastrar("Salão", 80,
                    List.of(novo("08:00", "12:00"), novo("11:00", "14:00"))))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("se sobrepõem");
        }
    }

    @Nested
    class Atualizar {

        private EspacoDeLazer espaco;
        private Turno manha;
        private Turno tarde;

        @BeforeEach
        void criarEspaco() {
            espaco = EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "12:00"), novo("14:00", "18:00")));
            // ids que o banco atribuiria
            espaco.getTurnos().forEach(turno -> turno.setId(UUID.randomUUID()));
            manha = espaco.getTurnosOrdenados().get(0);
            tarde = espaco.getTurnosOrdenados().get(1);
        }

        @Test
        void alteraNomeECapacidadeMantendoOsTurnos() {
            espaco.atualizar("Salão de Festas", 100,
                    List.of(existente(manha, "08:00", "12:00"), existente(tarde, "14:00", "18:00")), id -> false);

            assertThat(espaco.getNome()).isEqualTo("Salão de Festas");
            assertThat(espaco.getCapacidadeMaxima()).isEqualTo(100);
            assertThat(espaco.getTurnos()).containsExactlyInAnyOrder(manha, tarde);
        }

        @Test
        void adicionaRemoveEAlteraTurnosSemReserva() {
            espaco.atualizar("Salão", 80,
                    List.of(existente(manha, "07:00", "11:00"), novo("19:00", "23:00")), id -> false);

            assertThat(espaco.getTurnos()).doesNotContain(tarde).contains(manha).hasSize(2);
            assertThat(manha.getHorarioInicio()).isEqualTo(LocalTime.of(7, 0));
            assertThat(espaco.getTurnosOrdenados().get(1).getHorarioInicio()).isEqualTo(LocalTime.of(19, 0));
        }

        @Test
        void removerTurnoComReservaLancaConflito() {
            assertThatThrownBy(() -> espaco.atualizar("Salão", 80,
                    List.of(existente(manha, "08:00", "12:00")), id -> id.equals(tarde.getId())))
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("das 14:00 às 18:00 possui reservas e não pode ser removido");
            assertThat(espaco.getTurnos()).contains(tarde);
        }

        @Test
        void alterarHorarioDeTurnoComReservaLancaConflito() {
            assertThatThrownBy(() -> espaco.atualizar("Salão", 80,
                    List.of(existente(manha, "09:00", "12:00"), existente(tarde, "14:00", "18:00")),
                    id -> id.equals(manha.getId())))
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("não pode ter o horário alterado");
            assertThat(manha.getHorarioInicio()).isEqualTo(LocalTime.of(8, 0));
        }

        @Test
        void turnoComReservaPodeSerMantidoSemAlteracao() {
            espaco.atualizar("Salão", 120,
                    List.of(existente(manha, "08:00", "12:00"), existente(tarde, "14:00", "18:00")), id -> true);

            assertThat(espaco.getCapacidadeMaxima()).isEqualTo(120);
        }

        @Test
        void turnoDeOutroEspacoLancaRegraDeNegocio() {
            DadosTurno alheio = new DadosTurno(UUID.randomUUID(), LocalTime.of(19, 0), LocalTime.of(22, 0));

            assertThatThrownBy(() -> espaco.atualizar("Salão", 80, List.of(alheio), id -> false))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("não pertence a este espaço");
        }

        @Test
        void turnosSobrepostosNaEdicaoLancamRegraDeNegocio() {
            assertThatThrownBy(() -> espaco.atualizar("Salão", 80,
                    List.of(existente(manha, "08:00", "12:00"), novo("10:00", "13:00")), id -> false))
                    .isInstanceOf(RegraDeNegocioException.class);
            assertThat(espaco.getTurnos()).hasSize(2);
        }
    }

    @Nested
    class AlterarStatus {

        @Test
        void inativarEReativar() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "12:00")));

            espaco.inativar(false);
            assertThat(espaco.getStatus()).isEqualTo(StatusAtividade.INATIVO);
            assertThat(espaco.estaAtivo()).isFalse();

            espaco.ativar();
            assertThat(espaco.estaAtivo()).isTrue();
        }

        @Test
        void inativarEspacoJaInativoLancaConflito() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "12:00")));
            espaco.inativar(false);

            assertThatThrownBy(() -> espaco.inativar(false))
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("já está inativo");
        }

        @Test
        void inativarComReservasFuturasLancaConflito() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "12:00")));

            assertThatThrownBy(() -> espaco.inativar(true))
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("possui reservas ativas");
            assertThat(espaco.estaAtivo()).isTrue();
        }

        @Test
        void ativarEspacoJaAtivoLancaConflito() {
            EspacoDeLazer espaco = EspacoDeLazer.cadastrar("Salão", 80, List.of(novo("08:00", "12:00")));

            assertThatThrownBy(espaco::ativar)
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("já está ativo");
        }
    }
}
