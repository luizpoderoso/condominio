package br.com.gestao.condominio.financas.infrastructure.gateway;

import br.com.gestao.condominio.core.exception.GatewayIndisponivelException;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.SolicitacaoPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import com.mercadopago.exceptions.MPInvalidWebhookSignatureException;
import com.mercadopago.webhook.WebhookSignatureValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** adaptador do Mercado Pago: Checkout Pro pela API de Orders */
@Slf4j
@Component
public class GatewayPagamentoMercadoPago implements GatewayPagamento {

    private static final ParameterizedTypeReference<Map<String, Object>> MAPA = new ParameterizedTypeReference<>() {};

    private final RestClient http;
    private final boolean configurado;
    private final String segredoWebhook;
    private final String urlSucesso;
    private final String urlFalha;
    private final String urlPendente;

    @Autowired
    public GatewayPagamentoMercadoPago(
            @Value("${app.pagamento.mercadopago.base-url:https://api.mercadopago.com}") String baseUrl,
            @Value("${app.pagamento.mercadopago.access-token:}") String accessToken,
            @Value("${app.pagamento.mercadopago.webhook-secret:}") String segredoWebhook,
            @Value("${app.pagamento.mercadopago.success-url:}") String urlSucesso,
            @Value("${app.pagamento.mercadopago.failure-url:}") String urlFalha,
            @Value("${app.pagamento.mercadopago.pending-url:}") String urlPendente) {
        this(RestClient.builder(), baseUrl, accessToken, segredoWebhook, urlSucesso, urlFalha, urlPendente);
    }

    GatewayPagamentoMercadoPago(RestClient.Builder builder, String baseUrl, String accessToken, String segredoWebhook,
                                String urlSucesso, String urlFalha, String urlPendente) {
        // Sem token o app sobe normalmente (dev, testes); só o pagamento fica indisponível
        this.configurado = accessToken != null && !accessToken.isBlank();
        this.http = builder
                .baseUrl(baseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
        this.segredoWebhook = segredoWebhook;
        this.urlSucesso = urlSucesso;
        this.urlFalha = urlFalha;
        this.urlPendente = urlPendente;
    }

    @Override
    public DadosPagamento criarPagamento(SolicitacaoPagamento solicitacao) {
        exigirCredenciais();
        String valor = solicitacao.valor().setScale(2, RoundingMode.HALF_UP).toPlainString();

        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("type", "online");
        corpo.put("processing_mode", "manual");
        corpo.put("total_amount", valor);
        corpo.put("external_reference", solicitacao.idCobranca().toString());
        corpo.put("description", solicitacao.descricao());
        corpo.put("payer", Map.of("email", solicitacao.emailPagador()));
        corpo.put("items", List.of(Map.of("title", solicitacao.descricao(), "unit_price", valor, "quantity", 1)));
        corpo.put("expiration_time", duracaoIso(solicitacao.expiraEm()));

        Map<String, Object> retornos = new LinkedHashMap<>();
        if (!urlSucesso.isBlank()) {
            retornos.put("success_url", urlSucesso);
            retornos.put("auto_return", "approved"); // exige success_url
        }
        if (!urlFalha.isBlank()) retornos.put("failure_url", urlFalha);
        if (!urlPendente.isBlank()) retornos.put("pending_url", urlPendente);
        if (!retornos.isEmpty())
            corpo.put("config", Map.of("online", retornos));

        try {
            Map<String, Object> resposta = http.post()
                    .uri("/v1/orders")
                    .header("X-Idempotency-Key", UUID.randomUUID().toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(corpo)
                    .retrieve()
                    .body(MAPA);
            return traduzir(resposta, solicitacao.expiraEm());
        } catch (RestClientException | IllegalStateException e) {
            log.error("Falha ao criar a order no Mercado Pago: {}", e.getMessage());
            throw new GatewayIndisponivelException("Falha ao criar o pagamento no gateway", e);
        }
    }

    @Override
    public Optional<DadosPagamento> consultarPagamento(String idTransacao) {
        exigirCredenciais();
        try {
            Map<String, Object> resposta = http.get()
                    .uri("/v1/orders/{id}", idTransacao)
                    .retrieve()
                    .body(MAPA);
            return Optional.of(traduzir(resposta, null));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException | IllegalStateException e) {
            log.error("Falha ao consultar a order {} no Mercado Pago: {}", idTransacao, e.getMessage());
            throw new GatewayIndisponivelException("Falha ao consultar o pagamento no gateway", e);
        }
    }

    private void exigirCredenciais() {
        if (!configurado) {
            log.error("Gateway de pagamentos sem credenciais: defina MERCADOPAGO_ACCESS_TOKEN");
            throw new GatewayIndisponivelException("Gateway de pagamentos não configurado");
        }
    }

    /** valida o cabeçalho x-signature com o validador oficial do SDK do Mercado Pago */
    @Override
    public boolean assinaturaValida(String idTransacao, String assinatura, String idRequisicao) {
        if (segredoWebhook == null || segredoWebhook.isBlank() || assinatura == null || idTransacao == null)
            return false;

        try {
            WebhookSignatureValidator.validate(assinatura, idRequisicao, idTransacao.toLowerCase(), segredoWebhook);
            return true;
        } catch (MPInvalidWebhookSignatureException e) {
            return false;
        } catch (Exception e) {
            log.debug("Assinatura da notificação não confere para o id {}: {}", idTransacao, e.getMessage());
            return false;
        }
    }

    /** o Mercado Pago recebe o prazo como duração ISO 8601 */
    static String duracaoIso(OffsetDateTime expiraEm) {
        long minutos = Math.max(1, (Duration.between(OffsetDateTime.now(), expiraEm).getSeconds() + 59) / 60);
        return "PT" + minutos + "M";
    }

    /** traduz resposta do Mercado Pago para um DTO que o sistema conhece */
    private DadosPagamento traduzir(Map<String, Object> resposta, OffsetDateTime expiraEmConhecido) {
        if (resposta == null || resposta.get("id") == null)
            throw new IllegalStateException("Resposta inesperada do gateway");

        Object valor = resposta.get("total_amount");
        StatusPagamentoGateway status = traduzirStatus(String.valueOf(resposta.get("status")));
        // "processada" só vale como paga se o valor pago cobre o total da order
        if (status == StatusPagamentoGateway.APROVADO && valor != null && resposta.get("total_paid_amount") != null
                && new BigDecimal(String.valueOf(resposta.get("total_paid_amount"))).compareTo(new BigDecimal(String.valueOf(valor))) < 0) {
            status = StatusPagamentoGateway.PENDENTE;
        }
        Object referencia = resposta.get("external_reference");
        Object link = resposta.get("checkout_url");

        return new DadosPagamento(
                String.valueOf(resposta.get("id")),
                status,
                valor == null ? null : new BigDecimal(String.valueOf(valor)),
                referencia == null ? null : String.valueOf(referencia),
                link == null ? null : String.valueOf(link),
                expiraEmConhecido != null ? expiraEmConhecido : calcularExpiracao(resposta));
    }

    /** a order informa a criação e a duração; o instante de expiração é a soma dos dois */
    private OffsetDateTime calcularExpiracao(Map<String, Object> resposta) {
        try {
            Object criada = resposta.get("created_date");
            Object duracao = resposta.get("expiration_time");
            if (criada == null || duracao == null) return null;
            return OffsetDateTime.parse(String.valueOf(criada)).plus(Duration.parse(String.valueOf(duracao)));
        } catch (RuntimeException e) {
            return null;
        }
    }

    static StatusPagamentoGateway traduzirStatus(String status) {
        return switch (status) {
            case "processed" -> StatusPagamentoGateway.APROVADO;
            case "failed" -> StatusPagamentoGateway.RECUSADO;
            case "canceled", "refunded" -> StatusPagamentoGateway.CANCELADO;
            default -> StatusPagamentoGateway.PENDENTE;
        };
    }
}
