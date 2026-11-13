package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.ChamadoFabrica;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResumoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

/** feat: adicionar fluxo de listagem de chamados */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class GerenciarChamadosControllerListagemTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final ChamadoFiltroDTO SEM_FILTRO = new ChamadoFiltroDTO(null, null, null);

    @Mock UsuarioContext usuarioContext;
    @Mock IIdentidadeIntegrationService identidadeService;
    @Mock ChamadoRepository chamadoRepository;
    @Captor ArgumentCaptor<Specification<Chamado>> specCaptor;
    @Captor ArgumentCaptor<Pageable> pageableCaptor;

    GerenciarChamadosController controller;
    Root<Chamado> root;
    Path<Object> caminhoUnidade;
    Path<Object> caminhoIdUnidade;

    @BeforeEach
    void preparar() {
        controller = new GerenciarChamadosController(usuarioContext, identidadeService, chamadoRepository, RELOGIO);
        root = mock(Root.class);
        caminhoUnidade = mock(Path.class);
        caminhoIdUnidade = mock(Path.class);
        lenient().when(root.get("unidade")).thenReturn(caminhoUnidade);
        lenient().when(caminhoUnidade.get("id")).thenReturn(caminhoIdUnidade);
    }

    private void logadoComo(Papel papel, UUID usuarioId) {
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(usuarioId, papel));
    }

    private Page<Chamado> umChamado() {
        return new PageImpl<>(List.of(ChamadoFabrica.aberto(ChamadoFabrica.unidade("101", "A"), "Vazamento", Instant.parse("2026-11-10T12:00:00Z"))));
    }

    /** Roda a Specification enviada ao repositório contra critérios falsos (sem banco). */
    private void avaliarSpecEnviada() {
        verify(chamadoRepository).findAll(specCaptor.capture(), pageableCaptor.capture());
        specCaptor.getValue().toPredicate(root, mock(CriteriaQuery.class), mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS));
    }

    @Test
    void moradorListaSomenteOsChamadosDasUnidadesDele() {
        UUID usuarioId = UUID.randomUUID();
        Set<UUID> unidadesDoMorador = Set.of(UUID.randomUUID());
        logadoComo(Papel.MORADOR, usuarioId);
        when(identidadeService.buscarIdsUnidadesDoUsuario(usuarioId)).thenReturn(unidadesDoMorador);
        when(chamadoRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(umChamado());

        Page<ChamadoResumoResponseDTO> pagina = controller.listar(SEM_FILTRO, PageRequest.of(0, 10));

        assertThat(pagina.getContent()).hasSize(1);
        assertThat(pagina.getContent().get(0).titulo()).isEqualTo("Vazamento");
        assertThat(pagina.getContent().get(0).status()).isEqualTo(StatusChamado.ABERTO);
        // A restrição chega à consulta: a Specification filtra pelas unidades do morador
        avaliarSpecEnviada();
        verify(caminhoIdUnidade).in(unidadesDoMorador);
    }

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"PORTEIRO", "SINDICO", "ADMINISTRADOR"})
    void equipeListaTodosOsChamadosSemRestricaoDeUnidade(Papel papel) {
        logadoComo(papel, UUID.randomUUID());
        when(chamadoRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(umChamado());

        controller.listar(SEM_FILTRO, PageRequest.of(0, 10));

        verifyNoInteractions(identidadeService);
        avaliarSpecEnviada();
        verify(root, never()).get("unidade");
    }

    @Test
    void descartaOSortDoClienteEMantemPaginaETamanho() {
        logadoComo(Papel.SINDICO, UUID.randomUUID());
        when(chamadoRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        controller.listar(SEM_FILTRO, PageRequest.of(2, 20, Sort.by(Sort.Direction.DESC, "titulo")));

        verify(chamadoRepository).findAll(specCaptor.capture(), pageableCaptor.capture());
        // quem ordena é a Specification (prioridade do status), não o cliente
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageableCaptor.getValue().getSort().isUnsorted()).isTrue();
    }
}
