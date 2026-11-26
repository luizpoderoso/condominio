package br.com.gestao.condominio.financas.infrastructure.gateway;

import br.com.gestao.condominio.core.exceptions.GatewayIndisponivelException;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.SolicitacaoPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GatewayPagamentoMercadoPagoTest {

    private static final String BASE = "https://mp.teste";
    private static final String SEGREDO = "segredo-do-webhook";

    private MockRestServiceServer servidor;
    private GatewayPagamentoMercadoPago gateway;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder();
        servidor = MockRestServiceServer.bindTo(builder).build();
        gateway = novoGateway(builder, SEGREDO, "https://meu.site/cobrancas", "https://meu.site/falha", "");
    }

    private static GatewayPagamentoMercadoPago novoGateway(RestClient.Builder builder, String segredo,
                                                          String sucesso, String falha, String pendente) {
        return new GatewayPagamentoMercadoPago(builder, BASE, "TOKEN", segredo, sucesso, falha, pendente);
    }

    private static final String RESPOSTA_ORDER = """
            {"id": "ORD01ABC", "status": "created", "status_detail": "created", "total_amount": "333.33",
             "external_reference": "REF", "expiration_time": "PT60M", "created_date": "2026-11-10T11:30:00.000-03:00",
             "checkout_url": "https://www.mercadopago.com.br/checkout/v1/redirect?order_id=ORD01ABC"}
            """;

    @Test
    void criaAOrderDoCheckoutProComOsDadosDaCobranca() {
        UUID idCobranca = UUID.randomUUID();
        servidor.expect(requestTo(BASE + "/v1/orders"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer TOKEN"))
                .andExpect(header("X-Idempotency-Key", org.hamcrest.Matchers.not(org.hamcrest.Matchers.emptyOrNullString())))
                .andExpect(jsonPath("$.type").value("online"))
                .andExpect(jsonPath("$.processing_mode").value("manual"))
                .andExpect(jsonPath("$.total_amount").value("333.33"))
                .andExpect(jsonPath("$.external_reference").value(idCobranca.toString()))
                .andExpect(jsonPath("$.payer.email").value("maria@teste.com"))
                .andExpect(jsonPath("$.items[0].unit_price").value("333.33"))
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andExpect(jsonPath("$.expiration_time").value(org.hamcrest.Matchers.matchesPattern("PT\\d+M")))
                .andExpect(jsonPath("$.config.online.success_url").value("https://meu.site/cobrancas"))
                .andExpect(jsonPath("$.config.online.auto_return").value("approved"))
                .andExpect(jsonPath("$.config.online.failure_url").value("https://meu.site/falha"))
                .andExpect(jsonPath("$.config.online.pending_url").doesNotExist())
                .andRespond(withSuccess(RESPOSTA_ORDER, MediaType.APPLICATION_JSON));
        OffsetDateTime expiraEm = OffsetDateTime.now().plusMinutes(60);

        DadosPagamento criado = gateway.criarPagamento(new SolicitacaoPagamento(
                idCobranca, new BigDecimal("333.33"), "Cobrança 11/2026", "maria@teste.com", expiraEm));

        assertThat(criado.idTransacao()).isEqualTo("ORD01ABC");
        assertThat(criado.status()).isEqualTo(StatusPagamentoGateway.PENDENTE);
        assertThat(criado.valor()).isEqualByComparingTo("333.33");
        assertThat(criado.linkPagamento()).endsWith("order_id=ORD01ABC");
        assertThat(criado.expiraEm()).isEqualTo(expiraEm);
        servidor.verify();
    }

    @Test
    void semUrlsDeRetornoOMercadoPagoNaoRecebeConfig() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer outro = MockRestServiceServer.bindTo(builder).build();
        GatewayPagamentoMercadoPago semRetorno = novoGateway(builder, SEGREDO, "", "", "");
        outro.expect(requestTo(BASE + "/v1/orders"))
                .andExpect(jsonPath("$.config").doesNotExist())
                .andRespond(withSuccess(RESPOSTA_ORDER, MediaType.APPLICATION_JSON));

        semRetorno.criarPagamento(new SolicitacaoPagamento(
                UUID.randomUUID(), BigDecimal.TEN, "x", "a@b.c", OffsetDateTime.now().plusHours(1)));

        outro.verify();
    }

    @Test
    void valorVaiComDuasCasasDecimais() {
        servidor.expect(requestTo(BASE + "/v1/orders"))
                .andExpect(jsonPath("$.total_amount").value("10.00"))
                .andRespond(withSuccess(RESPOSTA_ORDER, MediaType.APPLICATION_JSON));

        gateway.criarPagamento(new SolicitacaoPagamento(
                UUID.randomUUID(), BigDecimal.TEN, "x", "a@b.c", OffsetDateTime.now().plusHours(1)));

        servidor.verify();
    }

    @Test
    void erroNoGatewayAoCriarViraIndisponibilidade() {
        servidor.expect(requestTo(BASE + "/v1/orders")).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> gateway.criarPagamento(new SolicitacaoPagamento(
                UUID.randomUUID(), BigDecimal.TEN, "x", "a@b.c", OffsetDateTime.now().plusHours(1))))
                .isInstanceOf(GatewayIndisponivelException.class);
    }

    @Test
    void consultaTraduzOrderPagaECalculaAExpiracao() {
        servidor.expect(requestTo(BASE + "/v1/orders/ORD01ABC"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"id":"ORD01ABC","status":"processed","status_detail":"accredited","total_amount":"333.33",
                         "total_paid_amount":"333.33","external_reference":"REF",
                         "expiration_time":"PT60M","created_date":"2026-11-10T11:30:00.000-03:00"}
                        """, MediaType.APPLICATION_JSON));

        DadosPagamento pagamento = gateway.consultarPagamento("ORD01ABC").orElseThrow();

        assertThat(pagamento.status()).isEqualTo(StatusPagamentoGateway.APROVADO);
        assertThat(pagamento.valor()).isEqualByComparingTo("333.33");
        assertThat(pagamento.referenciaExterna()).isEqualTo("REF");
        assertThat(pagamento.linkPagamento()).isNull();
        assertThat(pagamento.expiraEm()).isEqualTo(OffsetDateTime.parse("2026-11-10T12:30:00-03:00"));
    }

    @Test
    void orderProcessadaComPagamentoMenorQueOTotalAindaNaoEPaga() {
        servidor.expect(requestTo(BASE + "/v1/orders/ORD01ABC"))
                .andRespond(withSuccess("""
                        {"id":"ORD01ABC","status":"processed","total_amount":"333.33","total_paid_amount":"100.00","external_reference":"REF"}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway.consultarPagamento("ORD01ABC").orElseThrow().status()).isEqualTo(StatusPagamentoGateway.PENDENTE);
    }

    @Test
    void aceitaDataDeCriacaoComNanossegundosEmUtc() {
        servidor.expect(requestTo(BASE + "/v1/orders/ORD01ABC"))
                .andRespond(withSuccess("""
                        {"id":"ORD01ABC","status":"created","total_amount":"50.00","expiration_time":"P1D",
                         "created_date":"2024-08-26T13:06:51.045317772Z"}
                        """, MediaType.APPLICATION_JSON));

        assertThat(gateway.consultarPagamento("ORD01ABC").orElseThrow().expiraEm())
                .isEqualTo(OffsetDateTime.parse("2024-08-27T13:06:51.045317772Z"));
    }

    @Test
    void consultaSemDadosDeExpiracaoDeixaOPrazoEmBranco() {
        servidor.expect(requestTo(BASE + "/v1/orders/ORD01ABC"))
                .andRespond(withSuccess("{\"id\":\"ORD01ABC\",\"status\":\"created\",\"total_amount\":\"10.00\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.consultarPagamento("ORD01ABC").orElseThrow().expiraEm()).isNull();
    }

    @Test
    void orderInexistenteVeioVazia() {
        servidor.expect(requestTo(BASE + "/v1/orders/999")).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(gateway.consultarPagamento("999")).isEmpty();
    }

    @Test
    void erroNaConsultaViraIndisponibilidade() {
        servidor.expect(requestTo(BASE + "/v1/orders/ORD01ABC")).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> gateway.consultarPagamento("ORD01ABC")).isInstanceOf(GatewayIndisponivelException.class);
    }

    @Test
    void traduzOsStatusDaOrder() {
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("processed")).isEqualTo(StatusPagamentoGateway.APROVADO);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("created")).isEqualTo(StatusPagamentoGateway.PENDENTE);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("processing")).isEqualTo(StatusPagamentoGateway.PENDENTE);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("action_required")).isEqualTo(StatusPagamentoGateway.PENDENTE);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("failed")).isEqualTo(StatusPagamentoGateway.RECUSADO);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("canceled")).isEqualTo(StatusPagamentoGateway.CANCELADO);
        assertThat(GatewayPagamentoMercadoPago.traduzirStatus("refunded")).isEqualTo(StatusPagamentoGateway.CANCELADO);
    }

    @Test
    void duracaoDoPrazoVaiEmMinutosNoFormatoIso() {
        assertThat(GatewayPagamentoMercadoPago.duracaoIso(OffsetDateTime.now().plusMinutes(60))).isEqualTo("PT60M");
    }

    // ---- Assinatura do webhook (validador oficial do SDK; o texto assinado segue a doc do Mercado Pago) ----

    private static String hmacSha256Hex(String segredo, String texto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }


    private String assinar(String id, String idRequisicao, String instante) {
        String manifesto = "id:" + id + ";request-id:" + idRequisicao + ";ts:" + instante + ";";
        return "ts=" + instante + ",v1=" + hmacSha256Hex(SEGREDO, manifesto);
    }

    @Test
    void aceitaAssinaturaCalculadaComOSegredo() {
        assertThat(gateway.assinaturaValida("123456", assinar("123456", "req-1", "1704908010"), "req-1")).isTrue();
    }

    @Test
    void idComLetrasEntraMinusculoNoTextoAssinado() {
        assertThat(gateway.assinaturaValida("ABC123", assinar("abc123", "req-1", "1704908010"), "req-1")).isTrue();
    }

    @Test
    void idDeOrderMaiusculoValidaQuandoOTextoAssinadoUsaMinusculas() {
        String id = "ORD01JQ4S4KY8HWQ6NA5PXB65B3D3";

        assertThat(gateway.assinaturaValida(id, assinar(id.toLowerCase(), "req-1", "1742505638683"), "req-1")).isTrue();
    }

    @Test
    void recusaAssinaturaMontadaComOIdEmMaiusculas() {
        String id = "ORD01JQ4S4KY8HWQ6NA5PXB65B3D3";

        assertThat(gateway.assinaturaValida(id, assinar(id, "req-1", "1742505638683"), "req-1")).isFalse();
    }

    @Test
    void semRequestIdOSegmentoSaiDoTextoAssinado() {
        String instante = "1742505638683";
        String assinatura = "ts=" + instante + ",v1=" + hmacSha256Hex(SEGREDO, "id:123456;ts:" + instante + ";");

        assertThat(gateway.assinaturaValida("123456", assinatura, null)).isTrue();
    }

    @Test
    void recusaAssinaturaDeOutroSegredoOuAdulterada() {
        String doutroSegredo = "ts=1704908010,v1=" + hmacSha256Hex("outro", "id:123456;request-id:req-1;ts:1704908010;");
        assertThat(gateway.assinaturaValida("123456", doutroSegredo, "req-1")).isFalse();

        // a assinatura vale para outro id de transação
        assertThat(gateway.assinaturaValida("999999", assinar("123456", "req-1", "1704908010"), "req-1")).isFalse();
    }

    @Test
    void recusaAssinaturaAusenteOuMalFormada() {
        assertThat(gateway.assinaturaValida("123456", null, "req-1")).isFalse();
        assertThat(gateway.assinaturaValida("123456", "lixo", "req-1")).isFalse();
        assertThat(gateway.assinaturaValida("123456", "ts=1", "req-1")).isFalse();
    }

    @Test
    void semSegredoConfiguradoRecusaTudo() {
        GatewayPagamentoMercadoPago semSegredo = novoGateway(RestClient.builder(), "", "", "", "");

        assertThat(semSegredo.assinaturaValida("123456", assinar("123456", "req-1", "1704908010"), "req-1")).isFalse();
    }

    @Test
    void semTokenOAppSobeMasOPagamentoFicaIndisponivel() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer nenhumaChamada = MockRestServiceServer.bindTo(builder).build();
        GatewayPagamentoMercadoPago semToken = new GatewayPagamentoMercadoPago(builder, BASE, " ", SEGREDO, "", "", "");

        assertThatThrownBy(() -> semToken.criarPagamento(new SolicitacaoPagamento(
                UUID.randomUUID(), BigDecimal.TEN, "x", "a@b.c", OffsetDateTime.now().plusHours(1))))
                .isInstanceOf(GatewayIndisponivelException.class);
        assertThatThrownBy(() -> semToken.consultarPagamento("ORD01ABC")).isInstanceOf(GatewayIndisponivelException.class);
        nenhumaChamada.verify(); // nada foi enviado ao Mercado Pago
    }
}
