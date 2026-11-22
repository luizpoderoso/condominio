package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.financas.application.dtos.CobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.dtos.PagamentoCobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.dtos.PagarCobrancaManualRequestDTO;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.SolicitacaoPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import br.com.gestao.condominio.financas.application.services.WebhookPagamentoService;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Pagar Cobrança pelo Gateway - abertura de pagamento e geração do link de checkout, baixa manual do Administrador
 * e recebimento da confirmação enviada pelo gateway repassada ao WebhookPagamentoService */
@RestController
public class PagarCobrancaController {

    private final CobrancaRepository cobrancaRepository;
    private final GatewayPagamento gateway;
    private final IIdentidadeIntegrationService identidadeService;
    private final IEspacosIntegrationService espacosService;
    private final UsuarioContext usuarioContext;
    private final Clock clock;
    private final WebhookPagamentoService webhookService;
    private final long minutosParaExpirar;

    public PagarCobrancaController(CobrancaRepository cobrancaRepository,
                                   GatewayPagamento gateway,
                                   IIdentidadeIntegrationService identidadeService,
                                   IEspacosIntegrationService espacosService,
                                   UsuarioContext usuarioContext,
                                   Clock clock,
                                   WebhookPagamentoService webhookService,
                                   @Value("${app.pagamento.minutos-para-expirar:60}") long minutosParaExpirar) {
        this.cobrancaRepository = cobrancaRepository;
        this.gateway = gateway;
        this.identidadeService = identidadeService;
        this.espacosService = espacosService;
        this.usuarioContext = usuarioContext;
        this.clock = clock;
        this.webhookService = webhookService;
        this.minutosParaExpirar = minutosParaExpirar;
    }

    @PostMapping("/cobrancas/{idCobranca}/pagamento")
    @PreAuthorize("hasRole('MORADOR')")
    public PagamentoCobrancaResponseDTO pagarCobranca(@PathVariable UUID idCobranca) {

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();
        Set<UUID> unidadesDoMorador = identidadeService.buscarIdsUnidadesDoUsuario(usuario.id());

        // Cobrança de outra unidade responde como inexistente, sem revelar dados de terceiros
        Cobranca cobranca = cobrancaRepository.findById(idCobranca)
                .filter(encontrada -> unidadesDoMorador.contains(encontrada.getUnidade().getId()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cobrança não encontrada"));

        cobranca.garantirQuePodeSerPaga();

        // Já existe um pagamento aberto? Reaproveita enquanto valer; do contrário, abre um novo
        Optional<DadosPagamento> aberto = reaproveitarPagamentoAberto(cobranca);
        if (aberto.isPresent())
            return PagamentoCobrancaResponseDTO.de(cobranca.getId(), aberto.get());

        String email = identidadeService.buscarUsuarioPorId(usuario.id()).getEmail();
        OffsetDateTime expiraEm = OffsetDateTime.now(clock).plusMinutes(minutosParaExpirar);
        String descricao = "Cobrança " + cobranca.getMesReferencia().getMonthValue() + "/" + cobranca.getMesReferencia().getYear()
                + " - Unidade " + cobranca.getUnidade().getNome() + " " + cobranca.getUnidade().getBloco();

        // se o gateway estiver fora do ar a exceção sobe e nada é gravado: o status da cobrança não muda
        DadosPagamento criado = gateway.criarPagamento(
                new SolicitacaoPagamento(cobranca.getId(), cobranca.getValorBase(), descricao, email, expiraEm));

        cobranca.registrarTransacao(criado.idTransacao());
        cobrancaRepository.save(cobranca);

        return PagamentoCobrancaResponseDTO.de(cobranca.getId(), criado);
    }

    @PostMapping("/cobrancas/{idCobranca}/pagamento-manual")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public CobrancaResponseDTO pagarCobrancaManual(@PathVariable UUID idCobranca,
                                                   @Valid @RequestBody PagarCobrancaManualRequestDTO req) {
        LocalDate hoje = LocalDate.now(clock);

        Cobranca cobranca = cobrancaRepository.buscarParaAtualizar(idCobranca)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cobrança não encontrada"));

        cobranca.registrarBaixaManual(req.dataPagamento(), hoje);
        cobrancaRepository.save(cobranca);

        UUID idUnidade = cobranca.getUnidade().getId();
        boolean restamVencidas = cobrancaRepository.existsByUnidadeIdAndStatusAndDataVencimentoBefore(
                idUnidade, StatusCobranca.PENDENTE, hoje);
        if (!restamVencidas)
            espacosService.marcarUnidadeComoAdimplente(idUnidade);

        return CobrancaResponseDTO.de(cobranca);
    }

    /** confirmação enviada pelo gateway: só recebe a notificação e repassa ao service. */
    @PostMapping("/pagamentos/webhook")
    public ResponseEntity<Void> receberNotificacao(
            @RequestParam(name = "data.id", required = false) String idTransacao,
            @RequestHeader(name = "x-signature", required = false) String assinatura,
            @RequestHeader(name = "x-request-id", required = false) String idRequisicao) {

        boolean aceita = webhookService.processarNotificacao(idTransacao, assinatura, idRequisicao);

        return aceita
                ? ResponseEntity.ok().build()
                : ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }

    private Optional<DadosPagamento> reaproveitarPagamentoAberto(Cobranca cobranca) {
        if (cobranca.getIdTransacao() == null)
            return Optional.empty();

        Optional<DadosPagamento> existente = gateway.consultarPagamento(cobranca.getIdTransacao());
        if (existente.isEmpty())
            return Optional.empty();

        DadosPagamento pagamento = existente.get();
        if (pagamento.status() == StatusPagamentoGateway.APROVADO)
            // aprovado, mas a confirmação ainda não chegou: abrir outro pagamento geraria cobrança em duplicidade
            throw new ConflitoException("O pagamento desta cobrança já foi aprovado e está sendo confirmado.");

        boolean expirou = pagamento.expiraEm() != null && pagamento.expiraEm().toInstant().isBefore(clock.instant());
        if (pagamento.status() == StatusPagamentoGateway.PENDENTE && !expirou && pagamento.linkPagamento() != null)
            return Optional.of(pagamento);

        return Optional.empty(); // recusado, cancelado ou expirado: nova via
    }
}
