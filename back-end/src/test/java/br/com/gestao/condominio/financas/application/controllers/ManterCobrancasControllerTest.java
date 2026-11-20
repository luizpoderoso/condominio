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
import br.com.gestao.condominio.financas.application.dtos.RegistrarCobrancaRequestDTO;
import br.com.gestao.condominio.financas.application.dtos.ValorBaseCobrancaResponseDTO;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import br.com.gestao.condominio.financas.infrastructure.repositories.DespesaRepository;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class ManterCobrancasControllerTest {

    // Hoje (no fuso do condomínio) é 2026-11-10
    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-10T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 11, 25);
    private static final CobrancaFiltroDTO SEM_FILTRO = new CobrancaFiltroDTO(null, null, null, null, null);

    @Mock CobrancaRepository cobrancaRepo;
    @Mock DespesaRepository despesaRepo;
    @Mock IEspacosIntegrationService espacosService;
    @Mock IIdentidadeIntegrationService identidadeService;
    @Mock UsuarioContext usuarioContext;

    ManterCobrancasController controller;

    @BeforeEach
    void preparar() {
        controller = new ManterCobrancasController(cobrancaRepo, despesaRepo, espacosService, RELOGIO, usuarioContext, identidadeService);
    }

    private void logadoComo(Papel papel, UUID usuarioId) {
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(usuarioId, papel));
    }

    private UnidadeHabitacional unidade(String nome) {
        UnidadeHabitacional unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());
        unidade.setNome(nome);
        return unidade;
    }

    private void unidadesOcupadas(UnidadeHabitacional... unidades) {
        when(espacosService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO)).thenReturn(List.of(unidades));
    }

    private void despesasDoMes(String total) {
        when(despesaRepo.somarDespesasPorStatusEAnoEMes(StatusDespesa.ATIVA, 2026, 11)).thenReturn(new BigDecimal(total));
    }

    // ---- Emissão ----

    @Test
    void emiteUmaCobrancaPendenteParaCadaUnidadeComOValorCalculado() {
        UnidadeHabitacional unidade101 = unidade("101"), unidade102 = unidade("102"), unidade103 = unidade("103");
        unidadesOcupadas(unidade101, unidade102, unidade103);
        despesasDoMes("1000.00");
        when(cobrancaRepo.saveAll(anyList())).thenAnswer(invocacao -> invocacao.getArgument(0));

        List<CobrancaResponseDTO> resposta = controller.registrarCobrancas(new RegistrarCobrancaRequestDTO(MES, VENCIMENTO));

        ArgumentCaptor<List<Cobranca>> salvas = ArgumentCaptor.forClass(List.class);
        verify(cobrancaRepo).saveAll(salvas.capture());
        assertThat(salvas.getValue()).hasSize(3);
        assertThat(salvas.getValue()).allSatisfy(cobranca -> {
            assertThat(cobranca.getValorBase()).isEqualByComparingTo("333.33");    // 1000 ÷ 3, arredondado
            assertThat(cobranca.getStatus()).isEqualTo(StatusCobranca.PENDENTE);
            assertThat(cobranca.getIdTransacao()).isNull();                         // só o gateway preenche
            assertThat(cobranca.getMesReferencia()).isEqualTo(LocalDate.of(2026, 11, 1));
            assertThat(cobranca.getDataVencimento()).isEqualTo(VENCIMENTO);
        });
        assertThat(resposta).hasSize(3);
    }

    @Test
    void naoEmiteQuandoNaoHaUnidadesAtivasEOcupadas() {
        when(espacosService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO)).thenReturn(List.of());

        assertThatThrownBy(() -> controller.registrarCobrancas(new RegistrarCobrancaRequestDTO(MES, VENCIMENTO)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(cobrancaRepo, never()).saveAll(anyList());
    }

    @Test
    void naoEmiteQuandoOMesNaoTemDespesasAtivas() {
        unidadesOcupadas(unidade("101"));
        despesasDoMes("0");

        assertThatThrownBy(() -> controller.registrarCobrancas(new RegistrarCobrancaRequestDTO(MES, VENCIMENTO)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(cobrancaRepo, never()).saveAll(anyList());
    }

    @Test
    void naoEmiteComVencimentoNoPassado() {
        assertThatThrownBy(() -> controller.registrarCobrancas(new RegistrarCobrancaRequestDTO(MES, LocalDate.of(2026, 11, 9))))
                .isInstanceOf(RegraDeNegocioException.class);

        verifyNoInteractions(espacosService);
        verify(cobrancaRepo, never()).saveAll(anyList());
    }

    @Test
    void naoEmiteCobrancaDuplicadaParaOMesmoMes() {
        UnidadeHabitacional unidade101 = unidade("101");
        unidadesOcupadas(unidade101);
        despesasDoMes("500.00");
        when(cobrancaRepo.existsByUnidadeIdAndMesReferencia(unidade101.getId(), LocalDate.of(2026, 11, 1))).thenReturn(true);

        assertThatThrownBy(() -> controller.registrarCobrancas(new RegistrarCobrancaRequestDTO(MES, VENCIMENTO)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(cobrancaRepo, never()).saveAll(anyList());
    }

    // ---- Cálculo da cota ----

    @Test
    void calculaACotaDividindoAsDespesasPelasUnidades() {
        when(espacosService.contarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO)).thenReturn(4);
        despesasDoMes("1000.00");

        ValorBaseCobrancaResponseDTO valor = controller.obterValorBaseCobranca(MES);

        assertThat(valor.mesReferencia()).isEqualTo(MES);
        assertThat(valor.totalDespesas()).isEqualByComparingTo("1000.00");
        assertThat(valor.quantidadeUnidades()).isEqualTo(4);
        assertThat(valor.valorBase()).isEqualByComparingTo("250.00");
    }

    // ---- Listagem ----

    @Test
    void moradorSemFiltroDeUnidadeVeSomenteAsCobrancasDasSuasUnidades() {
        UUID moradorId = UUID.randomUUID();
        Set<UUID> unidadesDoMorador = Set.of(UUID.randomUUID());
        logadoComo(Papel.MORADOR, moradorId);
        when(identidadeService.buscarIdsUnidadesDoUsuario(moradorId)).thenReturn(unidadesDoMorador);
        when(cobrancaRepo.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        controller.listarCobrancas(SEM_FILTRO, PageRequest.of(0, 10));

        // A Specification enviada ao repositório restringe pelas unidades do token
        ArgumentCaptor<Specification<Cobranca>> spec = ArgumentCaptor.forClass(Specification.class);
        verify(cobrancaRepo).findAll(spec.capture(), any(Pageable.class));
        Root<Cobranca> root = mock(Root.class);
        Path<Object> unidade = mock(Path.class);
        Path<Object> idUnidade = mock(Path.class);
        when(root.get("unidade")).thenReturn(unidade);
        when(unidade.get("id")).thenReturn(idUnidade);
        spec.getValue().toPredicate(root, mock(CriteriaQuery.class), mock(CriteriaBuilder.class));
        verify(idUnidade).in(unidadesDoMorador);
    }

    @Test
    void moradorPedindoUnidadeAlheiaRecebeNaoEncontradoESemConsultar() {
        UUID moradorId = UUID.randomUUID();
        logadoComo(Papel.MORADOR, moradorId);
        when(identidadeService.buscarIdsUnidadesDoUsuario(moradorId)).thenReturn(Set.of(UUID.randomUUID()));

        assertThatThrownBy(() -> controller.listarCobrancas(
                new CobrancaFiltroDTO(UUID.randomUUID(), null, null, null, null), PageRequest.of(0, 10)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(cobrancaRepo, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void administradorListaSemRestricaoDeUnidadeEComOrdenacaoFixa() {
        logadoComo(Papel.ADMINISTRADOR, UUID.randomUUID());
        when(cobrancaRepo.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        controller.listarCobrancas(SEM_FILTRO, PageRequest.of(1, 20, Sort.by("valorBase")));

        verifyNoInteractions(identidadeService);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(cobrancaRepo).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(Sort.Order.desc("dataVencimento"), Sort.Order.desc("id")));
    }

    // ---- Permissões ----

    @Test
    void soAdministradorEmiteECalculaEPorteiroNaoConsulta() throws NoSuchMethodException {
        Method listar = ManterCobrancasController.class.getMethod("listarCobrancas", CobrancaFiltroDTO.class, Pageable.class);
        Method valorBase = ManterCobrancasController.class.getMethod("obterValorBaseCobranca", YearMonth.class);
        Method registrar = ManterCobrancasController.class.getMethod("registrarCobrancas", RegistrarCobrancaRequestDTO.class);

        assertThat(regraDe(listar)).contains("MORADOR", "SINDICO", "ADMINISTRADOR").doesNotContain("PORTEIRO");
        for (Method escrita : List.of(valorBase, registrar)) {
            assertThat(regraDe(escrita)).contains("ADMINISTRADOR").doesNotContain("SINDICO", "MORADOR", "PORTEIRO");
        }
    }

    private String regraDe(Method metodo) {
        PreAuthorize regra = metodo.getAnnotation(PreAuthorize.class);
        assertThat(regra).as("%s sem @PreAuthorize", metodo.getName()).isNotNull();
        return regra.value();
    }
}
