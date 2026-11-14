package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.portaria.application.controller.ManterEncomendasController;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaResponseDTO;
import br.com.gestao.condominio.portaria.application.specs.EncomendaSpecs;
import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import br.com.gestao.condominio.portaria.infrastructure.repositories.EncomendaRepositoy;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** feat: manter encomendas - listagem de encomendas */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class ManterEncomendasControllerListagemTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final Instant AGORA = RELOGIO.instant();
    private static final Instant DE = Instant.parse("2026-11-01T03:00:00Z");
    private static final Instant ATE = Instant.parse("2026-11-10T03:00:00Z");
    private static final UUID USUARIO = UUID.randomUUID();
    private static final Set<UUID> UNIDADES_DO_MORADOR = Set.of(UUID.randomUUID(), UUID.randomUUID());

    @Mock EncomendaRepositoy encomendaRepositoy;
    @Mock IEspacosIntegrationService espacosIntegrationService;
    @Mock IIdentidadeIntegrationService identidadeIntegrationService;
    @Mock UsuarioContext usuarioContext;
    @Captor ArgumentCaptor<Specification<Encomenda>> specCaptor;
    @Captor ArgumentCaptor<Pageable> pageableCaptor;

    ManterEncomendasController controller;

    /** Filtros que a Specification enviada ao repositório aplicou, na ordem. Cada marcador registra a si mesmo. */
    List<String> filtrosAplicados;
    Specification<Encomenda> filtroDeData;
    Specification<Encomenda> filtroDeStatus;
    Specification<Encomenda> filtroDeUnidades;

    Page<Encomenda> paginaDoRepositorio = Page.empty();

    @BeforeEach
    void preparar() {
        controller = new ManterEncomendasController(encomendaRepositoy, espacosIntegrationService,
                identidadeIntegrationService, usuarioContext, RELOGIO);
        filtrosAplicados = new ArrayList<>();
        filtroDeData = (root, query, cb) -> { filtrosAplicados.add("data"); return null; };
        filtroDeStatus = (root, query, cb) -> { filtrosAplicados.add("status"); return null; };
        filtroDeUnidades = (root, query, cb) -> { filtrosAplicados.add("unidades"); return null; };
    }

    /** Sem filtro de status. */
    private Page<EncomendaResponseDTO> listarComo(Papel papel, Instant de, Instant ate, Pageable pageable) {
        return listarComo(papel, de, ate, null, pageable);
    }

    /**
     * Lista como o papel informado, com as Specifications trocadas pelos marcadores acima.
     * (Ponto 1 de 2 que depende da assinatura: listar(de, ate, status, pageable).)
     */
    private Page<EncomendaResponseDTO> listarComo(Papel papel, Instant de, Instant ate, StatusEncomenda status, Pageable pageable) {
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(USUARIO, papel));
        when(encomendaRepositoy.findAll(org.mockito.ArgumentMatchers.<Specification<Encomenda>>any(), any(Pageable.class)))
                .thenReturn(paginaDoRepositorio);
        if (papel == Papel.MORADOR) {
            when(identidadeIntegrationService.buscarIdsUnidadesDoUsuario(USUARIO)).thenReturn(UNIDADES_DO_MORADOR);
        }

        try (MockedStatic<EncomendaSpecs> specs = org.mockito.Mockito.mockStatic(EncomendaSpecs.class)) {
            specs.when(() -> EncomendaSpecs.comData(de, ate, AGORA)).thenReturn(filtroDeData);
            specs.when(() -> EncomendaSpecs.comStatus(status)).thenReturn(filtroDeStatus);
            if (papel == Papel.MORADOR) {
                specs.when(() -> EncomendaSpecs.dasUnidades(UNIDADES_DO_MORADOR)).thenReturn(filtroDeUnidades);
            }
            return controller.listar(de, ate, status, pageable);
        }
    }

    /** Executa a Specification que chegou ao repositório (contra critérios falsos), registrando os filtros aplicados. */
    private void aplicarSpecificationEnviada() {
        verify(encomendaRepositoy).findAll(specCaptor.capture(), pageableCaptor.capture());
        specCaptor.getValue().toPredicate(mock(Root.class), mock(CriteriaQuery.class), mock(CriteriaBuilder.class));
    }

    private static Encomenda encomenda(String unidade, String bloco, PorteEncomenda porte, String descricao) {
        UnidadeHabitacional destino = UnidadeHabitacional.cadastrar(unidade, bloco);
        destino.setId(UUID.randomUUID());
        Encomenda encomenda = Encomenda.registrar(destino, descricao, porte, AGORA.minusSeconds(3600));
        encomenda.setId(UUID.randomUUID());
        return encomenda;
    }

    // ---------- visibilidade por perfil ----------

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    void equipeVeTodasAsEncomendasSemFiltrarPorUnidade(Papel papel) {
        listarComo(papel, null, null, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status");
        verifyNoInteractions(identidadeIntegrationService);
    }

    @Test
    void moradorSoVeEncomendasDasPropriasUnidades() {
        listarComo(Papel.MORADOR, null, null, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status", "unidades");
        verify(identidadeIntegrationService).buscarIdsUnidadesDoUsuario(USUARIO);
    }

    // ---------- período ----------

    @Test
    void repassaOPeriodoEOInstanteAtualParaOFiltroDeData() {
        // o stub estático em listarComo exige exatamente (DE, ATE, AGORA): sem isso o filtro não seria aplicado
        listarComo(Papel.PORTEIRO, DE, ATE, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status");
    }

    @Test
    void semPeriodoOFiltroDeDataRecebeNulosEOInstanteAtual() {
        listarComo(Papel.PORTEIRO, null, null, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status");
    }

    // ---------- status ----------

    @ParameterizedTest
    @EnumSource(StatusEncomenda.class)
    void repassaOStatusInformadoParaOFiltroDeStatus(StatusEncomenda status) {
        // o stub estático em listarComo exige exatamente comStatus(status): sem isso o filtro não seria aplicado
        listarComo(Papel.PORTEIRO, null, null, status, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status");
    }

    @Test
    void semStatusOFiltroDeStatusRecebeNulo() {
        listarComo(Papel.PORTEIRO, null, null, null, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status");
    }

    @Test
    void moradorFiltrandoPorStatusContinuaLimitadoAsPropriasUnidades() {
        listarComo(Papel.MORADOR, DE, ATE, StatusEncomenda.PENDENTE, PageRequest.of(0, 10));

        aplicarSpecificationEnviada();
        assertThat(filtrosAplicados).containsExactly("data", "status", "unidades");
    }

    // ---------- ordenação e paginação ----------

    @Test
    void mantemPaginaETamanhoEOrdenaPelaDataDeRecebimentoDoMaisRecenteIgnorandoOSortDoCliente() {
        listarComo(Papel.PORTEIRO, null, null, PageRequest.of(2, 20, Sort.by(Sort.Direction.ASC, "porte")));

        verify(encomendaRepositoy).findAll(org.mockito.ArgumentMatchers.<Specification<Encomenda>>any(), pageableCaptor.capture());
        Pageable usado = pageableCaptor.getValue();
        assertThat(usado.getPageNumber()).isEqualTo(2);
        assertThat(usado.getPageSize()).isEqualTo(20);
        assertThat(usado.getSort().getOrderFor("dataRecebimento").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(usado.getSort().getOrderFor("porte")).isNull();
    }

    // ---------- resposta ----------

    @Test
    void converteAPaginaDeEncomendasEmDtosPreservandoOsTotais() {
        Encomenda grande = encomenda("101", "A", PorteEncomenda.GRANDE, "Caixa de eletrodoméstico");
        Encomenda semPorte = encomenda("202", "B", null, null);
        semPorte.setStatus(StatusEncomenda.ENTREGUE);
        paginaDoRepositorio = new PageImpl<>(List.of(grande, semPorte), PageRequest.of(1, 2), 5);

        Page<EncomendaResponseDTO> resposta = listarComo(Papel.ADMINISTRADOR, null, null, PageRequest.of(1, 2));

        assertThat(resposta.getContent()).containsExactly(
                new EncomendaResponseDTO(grande.getId(), "101", "A", "Caixa de eletrodoméstico",
                        grande.getDataRecebimento(), PorteEncomenda.GRANDE, StatusEncomenda.PENDENTE),
                new EncomendaResponseDTO(semPorte.getId(), "202", "B", null,
                        semPorte.getDataRecebimento(), null, StatusEncomenda.ENTREGUE));
        assertThat(resposta.getTotalElements()).isEqualTo(5);
        assertThat(resposta.getTotalPages()).isEqualTo(3);
        assertThat(resposta.getNumber()).isEqualTo(1);
    }

    @Test
    void devolvePaginaVaziaQuandoNaoHaEncomendas() {
        Page<EncomendaResponseDTO> resposta = listarComo(Papel.MORADOR, null, null, PageRequest.of(0, 10));

        assertThat(resposta.getContent()).isEmpty();
        assertThat(resposta.getTotalElements()).isZero();
    }

    // ---------- contrato da rota ----------

    @Test
    void respondeAoGetEOsParametrosDeFiltroSaoOpcionais() throws NoSuchMethodException {
        Method listar = metodoListar();

        assertThat(listar.getAnnotation(GetMapping.class)).as("método sem @GetMapping").isNotNull();
        for (int i : new int[]{0, 1, 2}) { // de, ate, status
            RequestParam parametro = listar.getParameters()[i].getAnnotation(RequestParam.class);
            assertThat(parametro).as("parâmetro %d sem @RequestParam", i).isNotNull();
            assertThat(parametro.required()).isFalse();
        }
    }

    @Test
    void aConsultaEhSomenteLeitura() throws NoSuchMethodException {
        org.springframework.transaction.annotation.Transactional transacao = metodoListar()
                .getAnnotation(org.springframework.transaction.annotation.Transactional.class);

        assertThat(transacao).as("método sem @Transactional").isNotNull();
        assertThat(transacao.readOnly()).isTrue();
    }

    @Test
    void todosOsPerfisPodemListar() throws NoSuchMethodException {
        PreAuthorize regra = metodoListar().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("MORADOR", "PORTEIRO", "SINDICO", "ADMINISTRADOR");
    }

    /** Ponto 2 de 2 que depende da assinatura: listar(de, ate, status, pageable). */
    private static Method metodoListar() throws NoSuchMethodException {
        return ManterEncomendasController.class.getMethod("listar", Instant.class, Instant.class, StatusEncomenda.class, Pageable.class);
    }
}