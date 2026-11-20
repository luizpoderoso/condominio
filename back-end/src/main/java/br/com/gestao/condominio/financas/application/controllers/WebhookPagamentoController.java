package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** confirmação do pagamento enviada pelo gateway */
@Slf4j
@RestController
@RequestMapping("/pagamentos")
@RequiredArgsConstructor
public class WebhookPagamentoController {

    private final CobrancaRepository cobrancaRepository;
    private final GatewayPagamento gateway;
    private final IEspacosIntegrationService espacosService;
    private final Clock clock;

    @PostMapping("/webhook")
    @Transactional
    public ResponseEntity<Void> receberNotificacao(
            @RequestParam(name = "data.id", required = false) String idTransacao,
            @RequestHeader(name = "x-signature", required = false) String assinatura,
            @RequestHeader(name = "x-request-id", required = false) String idRequisicao) {

        if (idTransacao == null || idTransacao.isBlank()
                || !gateway.assinaturaValida(idTransacao, assinatura, idRequisicao)) {
            log.warn("Notificação de pagamento descartada: assinatura não reconhecida (transação={})", idTransacao);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        // o pagamento é lido no gateway, nunca do corpo da notificação
        Optional<DadosPagamento> consulta = gateway.consultarPagamento(idTransacao);
        if (consulta.isEmpty())
            return descartar("transação desconhecida no gateway", idTransacao);

        DadosPagamento pagamento = consulta.get();

        Optional<UUID> idCobranca = interpretarReferencia(pagamento.referenciaExterna());
        Optional<Cobranca> encontrada = idCobranca.flatMap(cobrancaRepository::buscarParaAtualizar);
        if (encontrada.isEmpty())
            return descartar("cobrança inexistente", idTransacao);

        Cobranca cobranca = encontrada.get();

        if (cobranca.estaPaga()) {
            if (pagamento.status() == StatusPagamentoGateway.APROVADO && !idTransacao.equals(cobranca.getIdTransacao())) {
                log.warn("Pagamento em duplicidade: cobrança {} já estava paga e a transação {} também foi aprovada. Verificar estorno.",
                        cobranca.getId(), idTransacao);
            } else {
                log.info("Notificação ignorada: cobrança {} já está paga (transação={})", cobranca.getId(), idTransacao);
            }
            return ResponseEntity.ok().build();
        }
        if (pagamento.valor() == null || pagamento.valor().compareTo(cobranca.getValorBase()) != 0)
            return descartar("valor diverge do esperado na cobrança " + cobranca.getId(), idTransacao);

        switch (pagamento.status()) {
            case APROVADO -> confirmar(cobranca, idTransacao);
            case RECUSADO, CANCELADO, EXPIRADO -> {
                if (idTransacao.equals(cobranca.getIdTransacao())) {
                    cobranca.liberarParaNovaTentativa();
                    cobrancaRepository.save(cobranca);
                }
                log.info("Pagamento {} da cobrança {} terminou como {}", idTransacao, cobranca.getId(), pagamento.status());
            }
            case PENDENTE -> log.info("Notificação ignorada: pagamento {} ainda pendente no gateway", idTransacao);
        }
        return ResponseEntity.ok().build();
    }

    /** marca a cobrança como paga e, quitadas as vencidas, devolve a unidade à situação adimplente */
    private void confirmar(Cobranca cobranca, String idTransacao) {
        LocalDate hoje = LocalDate.now(clock);
        cobranca.registrarTransacao(idTransacao); // guarda a transação que de fato quitou a cobrança
        cobranca.confirmarPagamento(hoje);
        cobrancaRepository.save(cobranca);

        UUID idUnidade = cobranca.getUnidade().getId();
        boolean restamVencidas = cobrancaRepository.existsByUnidadeIdAndStatusAndDataVencimentoBefore(
                idUnidade, StatusCobranca.PENDENTE, hoje);
        if (!restamVencidas)
            espacosService.marcarUnidadeComoAdimplente(idUnidade);

        log.info("Cobrança {} confirmada como paga (transação={})", cobranca.getId(), cobranca.getIdTransacao());
    }

    private Optional<UUID> interpretarReferencia(String referenciaExterna) {
        try {
            return Optional.of(UUID.fromString(referenciaExterna));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }

    private ResponseEntity<Void> descartar(String motivo, String idTransacao) {
        log.warn("Notificação de pagamento descartada: {} (transação={})", motivo, idTransacao);
        return ResponseEntity.ok().build();
    }
}
