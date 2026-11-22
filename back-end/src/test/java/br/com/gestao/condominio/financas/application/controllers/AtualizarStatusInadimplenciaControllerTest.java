package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.application.jobs.AtualizarStatusInadimplenciaController;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Rotina diária de atualização do status de inadimplência das unidades. */
class AtualizarStatusInadimplenciaControllerTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 20);

    private CobrancaRepository cobrancaRepository;
    private IEspacosIntegrationService espacosIntegrationService;
    private AtualizarStatusInadimplenciaController job;

    @BeforeEach
    void setUp() {
        cobrancaRepository = mock(CobrancaRepository.class);
        espacosIntegrationService = mock(IEspacosIntegrationService.class);

        // Relógio fixo em 20/11/2026 às 03:00, horário em que a rotina roda
        Clock clock = Clock.fixed(HOJE.atTime(3, 0).atZone(FUSO).toInstant(), FUSO);

        job = new AtualizarStatusInadimplenciaController(cobrancaRepository, espacosIntegrationService, clock);
    }

    private UnidadeHabitacional unidadeComId() {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.setId(UUID.randomUUID());
        return unidade;
    }

    private Cobranca cobrancaVencida(UnidadeHabitacional unidade, YearMonth mes) {
        return Cobranca.emitir(unidade, new BigDecimal("333.33"), mes.atDay(10), mes, mes.atDay(1)); // emitida no início do mês
    }

    @Test
    void consultaCobrancasPendentesVencidasAntesDeHojeEmUnidadesAdimplentes() {
        when(cobrancaRepository.findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(any(), any(), any()))
                .thenReturn(List.of());

        job.executarRotina();

        verify(cobrancaRepository).findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(
                StatusCobranca.PENDENTE, HOJE, StatusInadimplencia.ADIMPLENTE);
    }

    @Test
    void registraInadimplenciaDasUnidadesComCobrancasVencidas() {
        UnidadeHabitacional unidade1 = unidadeComId();
        UnidadeHabitacional unidade2 = unidadeComId();
        when(cobrancaRepository.findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(any(), any(), any()))
                .thenReturn(List.of(
                        cobrancaVencida(unidade1, YearMonth.of(2026, 11)),
                        cobrancaVencida(unidade2, YearMonth.of(2026, 11))));

        job.executarRotina();

        verify(espacosIntegrationService).registrarInadimplencia(List.of(unidade1.getId(), unidade2.getId()));
    }

    @Test
    void unidadeComVariasCobrancasVencidasEhRegistradaUmaUnicaVez() {
        UnidadeHabitacional unidade = unidadeComId();
        when(cobrancaRepository.findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(any(), any(), any()))
                .thenReturn(List.of(
                        cobrancaVencida(unidade, YearMonth.of(2026, 9)),
                        cobrancaVencida(unidade, YearMonth.of(2026, 10)),
                        cobrancaVencida(unidade, YearMonth.of(2026, 11))));

        job.executarRotina();

        verify(espacosIntegrationService).registrarInadimplencia(List.of(unidade.getId()));
    }

    @Test
    void semCobrancasVencidasNaoChamaOModuloDeEspacos() {
        when(cobrancaRepository.findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(any(), any(), any()))
                .thenReturn(List.of());

        job.executarRotina();

        verify(espacosIntegrationService, never()).registrarInadimplencia(anyList());
    }

    @Test
    void usaADataDoRelogioNoFusoDoCondominio() {
        // 02:30 UTC do dia 21 ainda é 23:30 do dia 20 em São Paulo
        Clock clockUtc = Clock.fixed(Instant.parse("2026-11-21T02:30:00Z"), FUSO);
        AtualizarStatusInadimplenciaController jobFuso =
                new AtualizarStatusInadimplenciaController(cobrancaRepository, espacosIntegrationService, clockUtc);
        when(cobrancaRepository.findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(any(), any(), any()))
                .thenReturn(List.of());

        jobFuso.executarRotina();

        verify(cobrancaRepository).findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(
                StatusCobranca.PENDENTE, HOJE, StatusInadimplencia.ADIMPLENTE);
        assertThat(LocalDate.now(clockUtc)).isEqualTo(HOJE);
    }
}
