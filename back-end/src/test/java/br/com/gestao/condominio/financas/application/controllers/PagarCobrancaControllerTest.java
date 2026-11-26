package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.GatewayIndisponivelException;
import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.financas.application.dtos.PagamentoCobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.SolicitacaoPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import br.com.gestao.condominio.financas.application.services.WebhookPagamentoService;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.bind.annotation.PostMapping;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Endpoints do controller: abrir o pagamento no gateway e receber o webhook do gateway */
@ExtendWith(MockitoExtension.class)
class PagarCobrancaControllerTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 10); // hoje, no fuso do condomínio
    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static final UUID MORADOR = UUID.randomUUID();

    @Mock CobrancaRepository cobrancaRepo;
    @Mock GatewayPagamento gateway;
    @Mock
    IdentidadeIntegrationService identidadeService;
    @Mock UsuarioContext usuarioContext;
    @Mock WebhookPagamentoService webhookService;

    PagarCobrancaController controller;
    UnidadeHabitacional unidade;
    UUID idCobranca;
    Cobranca cobranca;

    @BeforeEach
    void preparar() {
        controller = new PagarCobrancaController(cobrancaRepo, gateway, identidadeService, usuarioContext, RELOGIO, webhookService, 30);

        unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());
        unidade.setNome("101");
        unidade.setBloco("A");

        idCobranca = UUID.randomUUID();
        cobranca = Cobranca.emitir(unidade, new BigDecimal("333.33"), LocalDate.of(2026, 11, 25), MES, LocalDate.of(2026, 11, 1));
        ReflectionTestUtils.setField(cobranca, "id", idCobranca);
    }

    @Nested
    class PagarPeloGateway {

        private void moradorDaUnidade() {
            when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(MORADOR, Papel.MORADOR));
            when(identidadeService.buscarIdsUnidadesDoUsuario(MORADOR)).thenReturn(Set.of(unidade.getId()));
            when(cobrancaRepo.findById(idCobranca)).thenReturn(Optional.of(cobranca));
        }

        private void emailDoMorador() {
            when(identidadeService.buscarUsuarioPorId(MORADOR))
                    .thenReturn(new Usuario("Maria", "maria@teste.com", "00000000000", LocalDate.of(1990, 1, 1), "senha", LocalDate.now(RELOGIO)));
        }

        private DadosPagamento pagamento(String id, StatusPagamentoGateway status, OffsetDateTime expiraEm) {
            return new DadosPagamento(id, status, new BigDecimal("333.33"), idCobranca.toString(), "https://gateway/checkout/" + id, expiraEm);
        }

        @Test
        void abreOPagamentoNoGatewayEGuardaATransacaoSemConfirmarNada() {
            moradorDaUnidade();
            emailDoMorador();
            OffsetDateTime expira = OffsetDateTime.parse("2026-11-10T12:30:00-03:00");
            when(gateway.criarPagamento(any())).thenReturn(pagamento("TX-1", StatusPagamentoGateway.PENDENTE, expira));

            PagamentoCobrancaResponseDTO resposta = controller.pagarCobranca(idCobranca);

            ArgumentCaptor<SolicitacaoPagamento> pedido = ArgumentCaptor.forClass(SolicitacaoPagamento.class);
            verify(gateway).criarPagamento(pedido.capture());
            assertThat(pedido.getValue().idCobranca()).isEqualTo(idCobranca);
            assertThat(pedido.getValue().valor()).isEqualByComparingTo("333.33");
            assertThat(pedido.getValue().emailPagador()).isEqualTo("maria@teste.com");
            assertThat(pedido.getValue().expiraEm().toInstant()).isEqualTo(RELOGIO.instant().plusSeconds(30 * 60));

            assertThat(cobranca.getIdTransacao()).isEqualTo("TX-1");
            assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE); // só a confirmação do gateway paga (RF42)
            verify(cobrancaRepo).save(cobranca);
            assertThat(resposta.idTransacao()).isEqualTo("TX-1");
            assertThat(resposta.linkPagamento()).isEqualTo("https://gateway/checkout/TX-1");
        }

        @Test
        void cobrancaDeOutraUnidadeResponde404SemTocarNoGateway() {
            when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(MORADOR, Papel.MORADOR));
            when(identidadeService.buscarIdsUnidadesDoUsuario(MORADOR)).thenReturn(Set.of(UUID.randomUUID()));
            when(cobrancaRepo.findById(idCobranca)).thenReturn(Optional.of(cobranca));

            assertThatThrownBy(() -> controller.pagarCobranca(idCobranca)).isInstanceOf(RecursoNaoEncontradoException.class);

            verify(gateway, never()).criarPagamento(any());
        }

        @Test
        void cobrancaInexistenteResponde404() {
            when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(MORADOR, Papel.MORADOR));
            when(identidadeService.buscarIdsUnidadesDoUsuario(MORADOR)).thenReturn(Set.of(unidade.getId()));
            when(cobrancaRepo.findById(idCobranca)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> controller.pagarCobranca(idCobranca)).isInstanceOf(RecursoNaoEncontradoException.class);
        }

        @Test
        void cobrancaJaPagaInterrompeOProcesso() {
            moradorDaUnidade();
            cobranca.confirmarPagamento(LocalDate.of(2026, 11, 9));

            assertThatThrownBy(() -> controller.pagarCobranca(idCobranca))
                    .isInstanceOf(ConflitoException.class)
                    .hasMessageContaining("já está paga");

            verify(gateway, never()).criarPagamento(any());
        }

        @Test
        void gatewayIndisponivelNaoAlteraACobranca() {
            moradorDaUnidade();
            emailDoMorador();
            when(gateway.criarPagamento(any())).thenThrow(new GatewayIndisponivelException("fora do ar"));

            assertThatThrownBy(() -> controller.pagarCobranca(idCobranca)).isInstanceOf(GatewayIndisponivelException.class);

            assertThat(cobranca.getIdTransacao()).isNull();
            assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
            verify(cobrancaRepo, never()).save(any());
        }

        @Test
        void reaproveitaOPagamentoAindaValido() {
            moradorDaUnidade();
            cobranca.registrarTransacao("TX-1");
            when(gateway.consultarPagamento("TX-1")).thenReturn(Optional.of(
                    pagamento("TX-1", StatusPagamentoGateway.PENDENTE, OffsetDateTime.parse("2026-11-10T12:30:00-03:00"))));

            PagamentoCobrancaResponseDTO resposta = controller.pagarCobranca(idCobranca);

            assertThat(resposta.idTransacao()).isEqualTo("TX-1");
            verify(gateway, never()).criarPagamento(any());
        }

        @Test
        void pagamentoAbertoSemLinkNaoPodeSerReaproveitado() {
            moradorDaUnidade();
            emailDoMorador();
            cobranca.registrarTransacao("TX-1");
            when(gateway.consultarPagamento("TX-1")).thenReturn(Optional.of(new DadosPagamento(
                    "TX-1", StatusPagamentoGateway.PENDENTE, new BigDecimal("333.33"), idCobranca.toString(), null, null)));
            when(gateway.criarPagamento(any())).thenReturn(pagamento("TX-2", StatusPagamentoGateway.PENDENTE, null));

            assertThat(controller.pagarCobranca(idCobranca).idTransacao()).isEqualTo("TX-2");
        }

        @Test
        void pagamentoExpiradoGeraNovaVia() {
            moradorDaUnidade();
            emailDoMorador();
            cobranca.registrarTransacao("TX-1");
            when(gateway.consultarPagamento("TX-1")).thenReturn(Optional.of(
                    pagamento("TX-1", StatusPagamentoGateway.PENDENTE, OffsetDateTime.parse("2026-11-10T11:00:00-03:00")))); // passou do prazo
            when(gateway.criarPagamento(any())).thenReturn(
                    pagamento("TX-2", StatusPagamentoGateway.PENDENTE, OffsetDateTime.parse("2026-11-10T12:30:00-03:00")));

            PagamentoCobrancaResponseDTO resposta = controller.pagarCobranca(idCobranca);

            assertThat(resposta.idTransacao()).isEqualTo("TX-2");
            assertThat(cobranca.getIdTransacao()).isEqualTo("TX-2");
        }

        @Test
        void pagamentoRecusadoPermiteNovaTentativa() {
            moradorDaUnidade();
            emailDoMorador();
            cobranca.registrarTransacao("TX-1");
            when(gateway.consultarPagamento("TX-1")).thenReturn(Optional.of(pagamento("TX-1", StatusPagamentoGateway.RECUSADO, null)));
            when(gateway.criarPagamento(any())).thenReturn(pagamento("TX-2", StatusPagamentoGateway.PENDENTE, null));

            assertThat(controller.pagarCobranca(idCobranca).idTransacao()).isEqualTo("TX-2");
        }

        @Test
        void pagamentoAprovadoAindaSemConfirmacaoNaoGeraOutroPagamento() {
            moradorDaUnidade();
            cobranca.registrarTransacao("TX-1");
            when(gateway.consultarPagamento("TX-1")).thenReturn(Optional.of(pagamento("TX-1", StatusPagamentoGateway.APROVADO, null)));

            assertThatThrownBy(() -> controller.pagarCobranca(idCobranca)).isInstanceOf(ConflitoException.class);

            verify(gateway, never()).criarPagamento(any());
        }

        @Test
        void soMoradorPodePagar() throws Exception {
            PreAuthorize anotacao = PagarCobrancaController.class
                    .getMethod("pagarCobranca", UUID.class).getAnnotation(PreAuthorize.class);

            assertThat(anotacao.value()).isEqualTo("hasRole('MORADOR')");
        }
    }

    @Nested
    class ReceberNotificacao {

        private static final String TRANSACAO = "TX-1";
        private static final String ASSINATURA = "assinatura";
        private static final String REQUISICAO = "req-1";

        @Test
        void notificacaoAceitaPeloServiceResponde200() {
            when(webhookService.processarNotificacao(TRANSACAO, ASSINATURA, REQUISICAO)).thenReturn(true);

            ResponseEntity<Void> resposta = controller.receberNotificacao(TRANSACAO, ASSINATURA, REQUISICAO);

            assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
            verify(webhookService).processarNotificacao(TRANSACAO, ASSINATURA, REQUISICAO);
        }

        @Test
        void assinaturaNaoReconhecidaResponde401() {
            when(webhookService.processarNotificacao(TRANSACAO, ASSINATURA, REQUISICAO)).thenReturn(false);

            ResponseEntity<Void> resposta = controller.receberNotificacao(TRANSACAO, ASSINATURA, REQUISICAO);

            assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @Test
        void aUrlDoWebhookCadastradaNoGatewayContinuaAMesma() throws NoSuchMethodException {
            Method metodo = PagarCobrancaController.class
                    .getMethod("receberNotificacao", String.class, String.class, String.class);

            assertThat(metodo.getAnnotation(PostMapping.class).value()).containsExactly("/pagamentos/webhook");
        }
    }

    @Nested
    class Rotas {

        @Test
        void oCaminhoDoPagamentoPeloGatewayFoiMantido() throws NoSuchMethodException {
            Method pagar = PagarCobrancaController.class.getMethod("pagarCobranca", UUID.class);

            assertThat(pagar.getAnnotation(PostMapping.class).value()).containsExactly("/cobrancas/{idCobranca}/pagamento");
        }
    }
}
