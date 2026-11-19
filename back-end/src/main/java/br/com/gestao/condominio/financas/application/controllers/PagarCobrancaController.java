package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.financas.application.dtos.PagamentoCobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;
import br.com.gestao.condominio.financas.application.gateway.GatewayPagamento;
import br.com.gestao.condominio.financas.application.gateway.SolicitacaoPagamento;
import br.com.gestao.condominio.financas.application.gateway.StatusPagamentoGateway;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Pagar Cobrança pelo Gateway - abertura de pagamento e geração do link de checkout */
@RestController
@RequestMapping("/cobrancas")
public class PagarCobrancaController {

    private final CobrancaRepository cobrancaRepository;
    private final GatewayPagamento gateway;
    private final IIdentidadeIntegrationService identidadeService;
    private final UsuarioContext usuarioContext;
    private final Clock clock;
    private final long minutosParaExpirar;

    public PagarCobrancaController(CobrancaRepository cobrancaRepository,
                                   GatewayPagamento gateway,
                                   IIdentidadeIntegrationService identidadeService,
                                   UsuarioContext usuarioContext,
                                   Clock clock,
                                   @Value("${app.pagamento.minutos-para-expirar:60}") long minutosParaExpirar) {
        this.cobrancaRepository = cobrancaRepository;
        this.gateway = gateway;
        this.identidadeService = identidadeService;
        this.usuarioContext = usuarioContext;
        this.clock = clock;
        this.minutosParaExpirar = minutosParaExpirar;
    }

    @PostMapping("/{idCobranca}/pagamento")
    @PreAuthorize("hasRole('MORADOR')")
    public PagamentoCobrancaResponseDTO pagarCobranca(@PathVariable UUID idCobranca) {

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();
        Set<UUID> unidadesDoMorador = identidadeService.buscarIdsUnidadesDoUsuario(usuario.id());

        // Cobrança de outra unidade responde como inexistente, sem revelar dados de terceiros
        Cobranca cobranca = cobrancaRepository.findById(idCobranca)
                .filter(encontrada -> unidadesDoMorador.contains(encontrada.getUnidade().getId()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cobrança não encontrada"));

        if (cobranca.estaPaga())
            throw new ConflitoException("Esta cobrança já está paga");

        if (cobranca.getValorBase().signum() <= 0)
            throw new RegraDeNegocioException("Esta cobrança não possui valor a pagar");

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
