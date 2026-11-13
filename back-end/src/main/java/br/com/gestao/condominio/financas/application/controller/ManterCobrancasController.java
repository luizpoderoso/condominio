package br.com.gestao.condominio.financas.application.controller;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.application.services.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.application.dto.CobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.dto.RegistrarCobrancaRequestDTO;
import br.com.gestao.condominio.financas.application.dto.ValorBaseCobrancaResponseDTO;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import br.com.gestao.condominio.financas.infrastructure.repository.CobrancaRepository;
import br.com.gestao.condominio.financas.infrastructure.repository.DespesaRepository;
import br.com.gestao.condominio.financas.infrastructure.specifications.CobrancaSpecifications;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import lombok.RequiredArgsConstructor;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController 
@RequestMapping("/financas/cobrancas")
@RequiredArgsConstructor
public class ManterCobrancasController {

    private static final Sort ORDEM_LISTAGEM = Sort.by(Sort.Order.desc("dataVencimento"));

    private final CobrancaRepository cobrancaRepo;
    private final DespesaRepository despesaRepo;
    private final IEspacosIntegrationService espacoIntegrationService;
    private final Clock clock;
    private final UsuarioContext usuarioContext;


    // Listagem de cobranças com filtros
    // Filtro por unidade, status da cobrança, status de adimplência da unidade e mês de referência

    @GetMapping 
    @Transactional(readOnly = true)
    public List<CobrancaResponseDTO> listarCobrancas(
        @RequestParam(required = false) StatusInadimplencia statusInadimplencia,
        @RequestParam(required = false) StatusCobranca status,
        @RequestParam(required = false) LocalDate mesReferencia,
        @RequestParam UUID idUnidade, // ID unidade obrigatório?
        @RequestParam(required = false) LocalDate dataInicioVencimento){

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        List<Specification<Cobranca>> filtros = new ArrayList<>();


        if (usuario.papel() == Papel.MORADOR)
        {
            UUID idMorador = usuario.id();
            
            if (!espacoIntegrationService.isUnidadeDoMorador(idUnidade, idMorador)) // O que fazer para proteger contra alterações maliciosas no GET?
            {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem permissão para acessar cobranças de outras unidades habitacionais.");
            }
            
        }
        if (usuario.papel() == Papel.PORTEIRO)
        {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem permissão para listar cobranças.");
        }
        // Se não for morador ou porteiro, continua sem problemas
    
        if (idUnidade != null) filtros.add(CobrancaSpecifications.daUnidade(idUnidade));
        if (status != null) filtros.add(CobrancaSpecifications.comStatus(status));
        if (statusInadimplencia != null) filtros.add(CobrancaSpecifications.comStatusInadimplenciaUnidade(statusInadimplencia));
        if (mesReferencia != null) filtros.add(CobrancaSpecifications.doMesReferencia(mesReferencia));
        if (dataInicioVencimento != null) filtros.add(CobrancaSpecifications.vencendoAPartirDe(dataInicioVencimento));

        return cobrancaRepo.findAll(Specification.allOf(filtros), ORDEM_LISTAGEM).stream().map(CobrancaResponseDTO::de).toList();

    }

    /**
     * Cálculo da cota 
     * Calcula o valor da cota dividindo o total de despesas ativas no mês de referência pela quantidade de unidades ativas e ocupadas
     */
    @GetMapping("/valor-base")
    @Transactional(readOnly = true)
    public ValorBaseCobrancaResponseDTO obterValorBaseCobranca(
        @RequestParam LocalDate mesReferencia){

        UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();

        validarPerfilAdministrador(usuario);

        int quantidadeUnidades = espacoIntegrationService.contarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO);
        if (quantidadeUnidades == 0)
        {
            throw new RegraDeNegocioException("Não existem unidades habitacionais ativas e ocupadas para o cálculo da cota.");
        }
        BigDecimal totalDespesas = despesaRepo.somarDespesasPorStatusEAnoEMes(
            StatusDespesa.ATIVA, mesReferencia.getYear(), mesReferencia.getMonthValue());
        BigDecimal valorBase = calcularValorBase(totalDespesas, quantidadeUnidades);
        
        return new ValorBaseCobrancaResponseDTO(totalDespesas, quantidadeUnidades, valorBase); // retornar mês de referência?
    }

        /**
         * Registra novas cobranças vinculadas às unidades ativas e ocupadas 
         */
        @PostMapping 
        @ResponseStatus(HttpStatus.CREATED)
        @Transactional
        public List<CobrancaResponseDTO> registrarCobrancas(
            @RequestBody @Valid RegistrarCobrancaRequestDTO dto) // Acho que mudar RequestDTO para RegistrarCobrancaRequestDTO não tem problema né?
            {
                UsuarioAutenticado usuario = usuarioContext.obterUsuarioLogado();
                validarPerfilAdministrador(usuario);

                //Validação do DTO pela anotação @Valid

                List<UnidadeHabitacional> unidades = espacoIntegrationService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO);
                if (unidades.isEmpty())
                {
                    throw new RegraDeNegocioException("Não existem unidades habitacionais ativas e ocupadas para a geração de cobranças no momento.");
                }

                BigDecimal valorBase = dto.valorBase();
                if (valorBase == null)
                {
                    BigDecimal totalDespesas = despesaRepo.somarDespesasPorStatusEAnoEMes(StatusDespesa.ATIVA, dto.mesReferencia().getYear(), dto.mesReferencia().getMonthValue());
                    valorBase = calcularValorBase(totalDespesas, unidades.size());
                }

                List<Cobranca> novasCobrancas = new ArrayList<>();
                for (UnidadeHabitacional unidade : unidades)
                {
                    LocalDate competencia = dto.mesReferencia().withDayOfMonth(1); // Altera o dia para o primeiro dia do mês
                    if (cobrancaRepo.existsByUnidadeIdAndMesReferencia(unidade.getId(), competencia)) // Checagem para evitar cobranças duplicadas em um mesmo mês
                        throw new RegraDeNegocioException("Já existe uma cobrança registrada para a unidade " + unidade.getNome() + " neste mês de referência.");
                    
                    Cobranca cobranca = new Cobranca();
                    cobranca.setUnidade(unidade);
                    cobranca.setValorBase(valorBase);
                    cobranca.setDataVencimento(dto.dataVencimento());
                    cobranca.setMesReferencia(competencia);
                    cobranca.setStatus(StatusCobranca.PENDENTE);
                    cobranca.setIdTransacao(null); // Vem do gateway de pagamento, deve iniciar null
                    
                    novasCobrancas.add(cobranca);                    
                }

                List<Cobranca> cobrancasSalvas = cobrancaRepo.saveAll(novasCobrancas);
                return cobrancasSalvas.stream().map(CobrancaResponseDTO::de).toList();
            }

        /**
         * Divide o número total de despesas pelo número de unidades ativas para obter o valor base.
         * Se não houverem unidades habitacionais ativas, retorna 0.00
        */
        private BigDecimal calcularValorBase(BigDecimal totalDespesas, int quantidadeUnidades)
        {
            if (quantidadeUnidades <= 0)
                return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return totalDespesas.divide(BigDecimal.valueOf(quantidadeUnidades), 2, RoundingMode.HALF_UP);

        }

        /**
         * Temporário, valida o ID do requisitante.
         */
        private void validarPerfilAdministrador(UsuarioAutenticado usuario)
        {
            if (usuario.papel() != Papel.ADMINISTRADOR)
            {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você não tem permissão para executar essa ação.");
            }
        }
        
}
