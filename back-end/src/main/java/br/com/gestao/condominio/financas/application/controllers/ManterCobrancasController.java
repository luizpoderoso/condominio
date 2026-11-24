package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.financas.application.dtos.CobrancaFiltroDTO;
import br.com.gestao.condominio.financas.application.dtos.CobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.dtos.PagarCobrancaManualRequestDTO;
import br.com.gestao.condominio.financas.application.dtos.RegistrarCobrancaRequestDTO;
import br.com.gestao.condominio.financas.application.dtos.ValorBaseCobrancaResponseDTO;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import br.com.gestao.condominio.financas.infrastructure.repositories.DespesaRepository;
import br.com.gestao.condominio.financas.application.specs.CobrancaSpecs;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController 
@RequestMapping("/cobrancas")
@RequiredArgsConstructor
public class ManterCobrancasController {

    private static final Sort ORDEM_LISTAGEM = Sort.by(Sort.Order.desc("dataVencimento"), Sort.Order.desc("id"));

    private final CobrancaRepository cobrancaRepo;
    private final DespesaRepository despesaRepo;
    private final IEspacosIntegrationService espacoIntegrationService;
    private final Clock clock;
    private final UsuarioContext usuarioContext;
    private final IIdentidadeIntegrationService identidadeService;


    // Listagem de cobranças com filtros
    // Filtro por unidade, status da cobrança, status de adimplência da unidade, mês de referência e vencimento.
    // Morador só enxerga as unidades às quais está vinculado: o escopo vem do token, nunca da URL.

    @GetMapping 
    @PreAuthorize("hasAnyRole('MORADOR','SINDICO','ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public Page<CobrancaResponseDTO> listarCobrancas(CobrancaFiltroDTO filtro, Pageable pageable){

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        List<Specification<Cobranca>> filtros = new ArrayList<>();

        if (usuario.papel() == Papel.MORADOR)
        {
            Set<UUID> unidadesDoMorador = identidadeService.buscarIdsUnidadesDoUsuario(usuario.id());

            // Unidade de outra pessoa responde como inexistente, sem revelar que ela existe
            if (filtro.idUnidade() != null && !unidadesDoMorador.contains(filtro.idUnidade()))
            {
                throw new RecursoNaoEncontradoException("Unidade habitacional não encontrada");
            }
            filtros.add(CobrancaSpecs.dasUnidades(unidadesDoMorador));
        }
        // Síndico e Administrador consultam qualquer unidade

        if (filtro.idUnidade() != null) filtros.add(CobrancaSpecs.daUnidade(filtro.idUnidade()));
        if (filtro.status() != null) filtros.add(CobrancaSpecs.comStatus(filtro.status()));
        if (filtro.statusInadimplencia() != null) filtros.add(CobrancaSpecs.comStatusInadimplenciaUnidade(filtro.statusInadimplencia()));
        if (filtro.mesReferencia() != null) filtros.add(CobrancaSpecs.doMesReferencia(filtro.mesReferencia()));
        if (filtro.dataInicioVencimento() != null) filtros.add(CobrancaSpecs.vencendoAPartirDe(filtro.dataInicioVencimento()));

        // A ordenação é fixa: a enviada pelo cliente é ignorada
        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);
        return cobrancaRepo.findAll(Specification.allOf(filtros), paginacao).map(CobrancaResponseDTO::de);
    }

    /**
     * Cálculo da cota 
     * Calcula o valor da cota dividindo o total de despesas ativas no mês de referência pela quantidade de unidades ativas e ocupadas
     */
    @GetMapping("/valor-base")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional(readOnly = true)
    public ValorBaseCobrancaResponseDTO obterValorBaseCobranca(
        @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mesReferencia){

        int quantidadeUnidades = espacoIntegrationService.contarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO);
        if (quantidadeUnidades == 0)
        {
            throw new RegraDeNegocioException("Não existem unidades habitacionais ativas e ocupadas para o cálculo da cota.");
        }
        BigDecimal totalDespesas = somarDespesasAtivasDoMes(mesReferencia);
        BigDecimal valorBase = calcularValorBase(totalDespesas, quantidadeUnidades);
        
        return new ValorBaseCobrancaResponseDTO(mesReferencia, totalDespesas, quantidadeUnidades, valorBase);
    }

        /**
         * Registra novas cobranças vinculadas às unidades ativas e ocupadas 
         */
        @PostMapping 
        @PreAuthorize("hasRole('ADMINISTRADOR')")
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public List<CobrancaResponseDTO> registrarCobrancas(
            @RequestBody @Valid RegistrarCobrancaRequestDTO dto) // Acho que mudar RequestDTO para RegistrarCobrancaRequestDTO não tem problema né?
            {
                //Validação do DTO pela anotação @Valid

                LocalDate hoje = LocalDate.now(clock);
                // Conferido antes das consultas, para que essa seja a primeira resposta quando a data estiver errada
                Cobranca.validarVencimento(dto.dataVencimento(), hoje);

                List<UnidadeHabitacional> unidades = espacoIntegrationService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO);
                if (unidades.isEmpty())
                {
                    throw new RegraDeNegocioException("Não existem unidades habitacionais ativas e ocupadas para a geração de cobranças no momento.");
                }

                // O valor é sempre calculado pelo sistema: despesas ativas do mês ÷ unidades ativas e ocupadas
                BigDecimal valorBase = calcularValorBase(somarDespesasAtivasDoMes(dto.mesReferencia()), unidades.size());

                List<Cobranca> novasCobrancas = new ArrayList<>();
                for (UnidadeHabitacional unidade : unidades)
                {
                    LocalDate competencia = dto.mesReferencia().atDay(1); // O mês é gravado no primeiro dia
                    if (cobrancaRepo.existsByUnidadeIdAndMesReferencia(unidade.getId(), competencia)) // Checagem para evitar cobranças duplicadas em um mesmo mês
                        throw new RegraDeNegocioException("Já existe uma cobrança registrada para a unidade " + unidade.getNome() + " neste mês de referência.");
                    
                    novasCobrancas.add(Cobranca.emitir(unidade, valorBase, dto.dataVencimento(), dto.mesReferencia(), hoje));
                }

                List<Cobranca> cobrancasSalvas = cobrancaRepo.saveAll(novasCobrancas);
                return cobrancasSalvas.stream().map(CobrancaResponseDTO::de).toList();
            }

    /**
     * Baixa manual: o Administrador registra o pagamento de uma cobrança pendente na data informada.
     * Se a unidade ficar sem cobranças vencidas, ela volta a ser adimplente.
     */
    @PostMapping("/{idCobranca}/pagamento-manual")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @Transactional
    public CobrancaResponseDTO pagarCobrancaManual(@PathVariable UUID idCobranca,
                                                   @Valid @RequestBody PagarCobrancaManualRequestDTO req) {
        LocalDate hoje = LocalDate.now(clock);

        Cobranca cobranca = cobrancaRepo.buscarParaAtualizar(idCobranca)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cobrança não encontrada"));

        cobranca.registrarBaixaManual(req.dataPagamento(), hoje);
        cobrancaRepo.save(cobranca);

        UUID idUnidade = cobranca.getUnidade().getId();
        boolean restamVencidas = cobrancaRepo.existsByUnidadeIdAndStatusAndDataVencimentoBefore(
                idUnidade, StatusCobranca.PENDENTE, hoje);
        if (!restamVencidas)
            espacoIntegrationService.marcarUnidadeComoAdimplente(idUnidade);

        return CobrancaResponseDTO.de(cobranca);
    }

        /**
         * Soma das despesas ativas do mês de referência. Sem despesas não há o que ratear, então a operação é recusada.
         */
        private BigDecimal somarDespesasAtivasDoMes(YearMonth mesReferencia)
        {
            BigDecimal total = despesaRepo.somarDespesasPorStatusEAnoEMes(
                StatusDespesa.ATIVA, mesReferencia.getYear(), mesReferencia.getMonthValue());
            if (total.signum() == 0)
            {
                throw new RegraDeNegocioException("Não existem despesas ativas no mês de referência informado.");
            }
            return total;
        }

        /**
         * Divide o número total de despesas pelo número de unidades ativas para obter o valor base.
         * O resultado é arredondado em 2 casas, então a soma das cobranças pode diferir do total em alguns centavos.
         * Se não houverem unidades habitacionais ativas, retorna 0.00
        */
        private BigDecimal calcularValorBase(BigDecimal totalDespesas, int quantidadeUnidades)
        {
            if (quantidadeUnidades <= 0)
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return totalDespesas.divide(BigDecimal.valueOf(quantidadeUnidades), 2, RoundingMode.HALF_UP);

        }
        
}
