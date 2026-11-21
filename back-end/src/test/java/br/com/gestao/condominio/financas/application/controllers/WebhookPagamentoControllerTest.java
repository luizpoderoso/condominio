package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exception.GatewayIndisponivelException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WebhookPagamentoControllerTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 10);
    private static final String TRANSACAO = "TX-1";
    private static final String ASSINATURA = "assinatura-valida";

    @Mock CobrancaRepository cobrancaRepo;
    @Mock GatewayPagamento gateway;
    @Mock IEspacosIntegrationService espacosService;

    WebhookPagamentoController controller;
    UnidadeHabitacional unidade;
    UUID idCobranca;
    Cobranca cobranca;

    @BeforeEach
    void preparar() {
        controller = new WebhookPagamentoController(cobrancaRepo, gateway, espacosService, RELOGIO);

        unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());

        idCobranca = UUID.randomUUID();
        cobranca = Cobranca.emitir(unidade, new BigDecimal("333.33"), LocalDate.of(2026, 11, 25), YearMonth.of(2026, 11), LocalDate.of(2026, 11, 1));
        ReflectionTestUtils.setField(cobranca, "id", idCobranca);
        cobranca.registrarTransacao(TRANSACAO);
    }

    private void assinaturaAutentica() {
        when(gateway.assinaturaValida(TRANSACAO, ASSINATURA, "req-1")).thenReturn(true);
    }

    private void gatewayInforma(StatusPagamentoGateway status, String valor, String referencia) {
        assinaturaAutentica();
        when(gateway.consultarPagamento(TRANSACAO)).thenReturn(Optional.of(new DadosPagamento(
                TRANSACAO, status, new BigDecimal(valor), referencia, null, null)));
    }

    private void cobrancaExiste() {
        when(cobrancaRepo.buscarParaAtualizar(idCobranca)).thenReturn(Optional.of(cobranca));
    }

    private ResponseEntity<Void> receber() {
        return controller.receberNotificacao(TRANSACAO, ASSINATURA, "req-1");
    }

    private void assertNadaMudou() {
        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
        assertThat(cobranca.getIdTransacao()).isEqualTo(TRANSACAO);
        verify(cobrancaRepo, never()).save(any());
        verifyNoInteractions(espacosService);
    }

    @Test
    void aprovacaoConfirmaACobrancaERevertePraAdimplenteQuandoNaoRestamVencidas() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        cobrancaExiste();
        when(cobrancaRepo.existsByUnidadeIdAndStatusAndDataVencimentoBefore(unidade.getId(), StatusCobranca.PENDENTE, HOJE))
                .thenReturn(false);

        ResponseEntity<Void> resposta = receber();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.getDataPagamento()).isEqualTo(HOJE);
        assertThat(cobranca.getIdTransacao()).isEqualTo(TRANSACAO);
        verify(cobrancaRepo).save(cobranca);
        verify(espacosService).marcarUnidadeComoAdimplente(unidade.getId());
    }

    @Test
    void naoRevertePraAdimplenteEnquantoRestaCobrancaVencida() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        cobrancaExiste();
        when(cobrancaRepo.existsByUnidadeIdAndStatusAndDataVencimentoBefore(unidade.getId(), StatusCobranca.PENDENTE, HOJE))
                .thenReturn(true);

        receber();

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        verify(espacosService, never()).marcarUnidadeComoAdimplente(any());
    }

    @Test
    void assinaturaNaoReconhecidaDescartaSemConsultarOGateway() {
        when(gateway.assinaturaValida(TRANSACAO, ASSINATURA, "req-1")).thenReturn(false);

        ResponseEntity<Void> resposta = receber();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(gateway, never()).consultarPagamento(anyString());
        verifyNoInteractions(cobrancaRepo, espacosService);
    }

    @Test
    void notificacaoSemIdentificadorDaTransacaoEDescartada() {
        ResponseEntity<Void> resposta = controller.receberNotificacao(null, ASSINATURA, "req-1");

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(gateway, cobrancaRepo, espacosService);
    }

    @Test
    void transacaoDesconhecidaNoGatewayEDescartada() {
        assinaturaAutentica();
        when(gateway.consultarPagamento(TRANSACAO)).thenReturn(Optional.empty());

        ResponseEntity<Void> resposta = receber();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertNadaMudou();
    }

    @Test
    void cobrancaInexistenteEDescartada() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        when(cobrancaRepo.buscarParaAtualizar(idCobranca)).thenReturn(Optional.empty());

        receber();

        assertNadaMudou();
    }

    @Test
    void referenciaQueNaoEUmaCobrancaEDescartada() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", "lixo");

        receber();

        assertNadaMudou();
        verify(cobrancaRepo, never()).buscarParaAtualizar(any());
    }

    @Test
    void valorDivergenteEDescartado() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "10.00", idCobranca.toString());
        cobrancaExiste();

        receber();

        assertNadaMudou();
    }

    @Test
    void pagamentoDeViaAnteriorAindaAbertaQuitaACobranca() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        cobranca.registrarTransacao("TX-VIA-ATUAL"); // o morador abriu outra via depois, mas pagou esta
        cobrancaExiste();

        receber();

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PAGA);
        assertThat(cobranca.getIdTransacao()).isEqualTo(TRANSACAO); // fica registrada a transação que de fato pagou
        verify(cobrancaRepo).save(cobranca);
    }

    @Test
    void falhaDeViaAnteriorNaoLiberaAViaAtual() {
        gatewayInforma(StatusPagamentoGateway.CANCELADO, "333.33", idCobranca.toString());
        cobranca.registrarTransacao("TX-VIA-ATUAL");
        cobrancaExiste();

        receber();

        assertThat(cobranca.getIdTransacao()).isEqualTo("TX-VIA-ATUAL");
        verify(cobrancaRepo, never()).save(any());
    }

    @Test
    void segundoPagamentoDeUmaCobrancaJaPagaNaoMudaNada() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        cobranca.registrarTransacao("TX-PRIMEIRA");
        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 9));
        cobrancaExiste();

        ResponseEntity<Void> resposta = receber();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cobranca.getIdTransacao()).isEqualTo("TX-PRIMEIRA");
        verify(cobrancaRepo, never()).save(any());
        verifyNoInteractions(espacosService);
    }

    @Test
    void notificacaoRepetidaDeCobrancaJaPagaEIgnorada() {
        gatewayInforma(StatusPagamentoGateway.APROVADO, "333.33", idCobranca.toString());
        cobranca.confirmarPagamento(LocalDate.of(2026, 11, 9));
        cobrancaExiste();

        ResponseEntity<Void> resposta = receber();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(cobranca.getDataPagamento()).isEqualTo(LocalDate.of(2026, 11, 9)); // não regravou
        verify(cobrancaRepo, never()).save(any());
        verifyNoInteractions(espacosService);
    }

    @Test
    void pagamentoRecusadoMantemPendenteELiberaNovaTentativa() {
        gatewayInforma(StatusPagamentoGateway.RECUSADO, "333.33", idCobranca.toString());
        cobrancaExiste();

        receber();

        assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
        assertThat(cobranca.getIdTransacao()).isNull();
        verify(cobrancaRepo).save(cobranca);
        verifyNoInteractions(espacosService);
    }

    @Test
    void pagamentoAindaPendenteNoGatewayNaoAlteraNada() {
        gatewayInforma(StatusPagamentoGateway.PENDENTE, "333.33", idCobranca.toString());
        cobrancaExiste();

        receber();

        assertNadaMudou();
    }

    @Test
    void gatewayIndisponivelPropagaParaOGatewayReenviar() {
        assinaturaAutentica();
        when(gateway.consultarPagamento(TRANSACAO)).thenThrow(new GatewayIndisponivelException("fora do ar"));

        assertThatThrownBy(this::receber).isInstanceOf(GatewayIndisponivelException.class);

        assertNadaMudou();
    }
}
