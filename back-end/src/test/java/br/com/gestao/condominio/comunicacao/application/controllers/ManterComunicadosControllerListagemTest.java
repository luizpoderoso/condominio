package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoFiltroDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.interfaces.IdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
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
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Fluxo de listagem de comunicados */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class ManterComunicadosControllerListagemTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    @Mock(answer = Answers.RETURNS_DEEP_STUBS) UsuarioContext usuarioContext;
    @Mock
    IdentidadeIntegrationService identidadeService;
    @Mock ComunicadoRepository comunicadoRepository;
    @Mock Usuario emissor;
    @Captor ArgumentCaptor<Specification<Comunicado>> specCaptor;
    @Captor ArgumentCaptor<Pageable> pageableCaptor;

    ManterComunicadosController controller;

    @BeforeEach
    void preparar() {
        controller = new ManterComunicadosController(usuarioContext, identidadeService, comunicadoRepository, RELOGIO);
        lenient().when(emissor.getNomeCompleto()).thenReturn("Ricardo Martins");
        lenient().when(comunicadoRepository.findAll(org.mockito.ArgumentMatchers.<Specification<Comunicado>>any(), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(Page.empty());
    }

    private void logadoComo(Papel papel) {
        when(usuarioContext.obterUsuarioLogado().papel()).thenReturn(papel);
    }

    /** Roda a Specification enviada ao repositório contra critérios falsos e devolve o status que ela filtra. */
    private StatusComunicado statusFiltrado() {
        verify(comunicadoRepository).findAll(specCaptor.capture(), pageableCaptor.capture());
        Root<Comunicado> root = mock(Root.class);
        Path<Object> caminhoStatus = mock(Path.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);
        when(root.get("status")).thenReturn(caminhoStatus);
        specCaptor.getValue().toPredicate(root, mock(CriteriaQuery.class), criteriaBuilder);

        ArgumentCaptor<Object> valor = ArgumentCaptor.forClass(Object.class);
        verify(criteriaBuilder).equal(org.mockito.ArgumentMatchers.eq(caminhoStatus), valor.capture());
        return (StatusComunicado) valor.getValue();
    }

    // ---- Visibilidade ----

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"MORADOR", "PORTEIRO"})
    void moradorEPorteiroSoVeemAtivosMesmoPedindoInativos(Papel papel) {
        logadoComo(papel);

        controller.listar(new ComunicadoFiltroDTO(StatusComunicado.INATIVO, null, null), PageRequest.of(0, 10));

        assertThat(statusFiltrado()).isEqualTo(StatusComunicado.ATIVO);
    }

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"SINDICO", "ADMINISTRADOR"})
    void sindicoEAdministradorPodemFiltrarInativos(Papel papel) {
        logadoComo(papel);

        controller.listar(new ComunicadoFiltroDTO(StatusComunicado.INATIVO, null, null), PageRequest.of(0, 10));

        assertThat(statusFiltrado()).isEqualTo(StatusComunicado.INATIVO);
    }

    // ---- Ordenação e paginação ----

    @Test
    void ordenaDoMaisRecenteParaOMaisAntigoIgnorandoOSortDoCliente() {
        logadoComo(Papel.MORADOR);

        controller.listar(new ComunicadoFiltroDTO(null, null, null),
                PageRequest.of(2, 20, Sort.by(Sort.Direction.ASC, "titulo")));

        verify(comunicadoRepository).findAll(specCaptor.capture(), pageableCaptor.capture());
        Pageable usado = pageableCaptor.getValue();
        assertThat(usado.getPageNumber()).isEqualTo(2);
        assertThat(usado.getPageSize()).isEqualTo(20);
        assertThat(usado.getSort().getOrderFor("dataPublicacao").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(usado.getSort().getOrderFor("titulo")).isNull();
    }
}
