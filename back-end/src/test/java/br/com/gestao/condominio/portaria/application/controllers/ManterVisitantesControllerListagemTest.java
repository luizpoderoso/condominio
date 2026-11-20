package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.portaria.application.controller.ManterVisitantesController;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Manter visitantes: listagem de visitantes */
@ExtendWith(MockitoExtension.class)
class ManterVisitantesControllerListagemTest {

  @Mock
  VisitanteRepository visitanteRepository;
  @Captor
  ArgumentCaptor<Pageable> pageableCaptor;
  @Captor
  ArgumentCaptor<Specification<Visitante>> specCaptor;

  // Criteria API simulada: permite executar a Specification real sem banco de
  // dados
  @Mock
  Root<Visitante> root;
  @Mock
  CriteriaQuery<?> query;
  @Mock
  CriteriaBuilder criteriaBuilder;
  @Mock
  Path<String> caminhoNome;
  @Mock
  Path<Object> caminhoStatus;
  @Mock
  Expression<String> nomeEmMinusculas;
  @Mock
  Predicate predicadoSemFiltro;

  ManterVisitantesController controller;

  @BeforeEach
  void preparar() {
    controller = new ManterVisitantesController(visitanteRepository);
  }

  private static Visitante visitante(String nome, String cpf) {
    Visitante visitante = Visitante.registrar(nome, cpf);
    visitante.setId(UUID.randomUUID());
    return visitante;
  }

  private void repositorioDevolve(Page<Visitante> pagina) {
    when(visitanteRepository.findAll(org.mockito.ArgumentMatchers.<Specification<Visitante>>any(), any(Pageable.class)))
        .thenReturn(pagina);
  }

  // ---------- filtro por nome e apenas ativos ----------

  /**
   * Captura a Specification que o controlador entregou ao repositório e a executa
   * contra uma Criteria API simulada, verificando o comportamento (o que é
   * filtrado) em vez de como a Specification foi montada.
   */
  private void executarSpecificationEntregueAoRepositorio() {
    verify(visitanteRepository).findAll(specCaptor.capture(), any(Pageable.class));
    specCaptor.getValue().toPredicate(root, query, criteriaBuilder);
  }

  @Test
  void filtraPorNomeEApenasVisitantesAtivos() {
    when(root.<String>get("nome")).thenReturn(caminhoNome);
    when(root.get("status")).thenReturn(caminhoStatus);
    when(criteriaBuilder.lower(caminhoNome)).thenReturn(nomeEmMinusculas);
    repositorioDevolve(Page.empty());

    controller.listar("Carlos", PageRequest.of(0, 10));

    executarSpecificationEntregueAoRepositorio();
    verify(criteriaBuilder).like(nomeEmMinusculas, "%carlos%");
    verify(criteriaBuilder).equal(caminhoStatus, StatusVisitante.ATIVO);
  }

  @Test
  void semNomeNaoFiltraPorNomeMasMantemApenasAtivos() {
    when(root.get("status")).thenReturn(caminhoStatus);
    when(criteriaBuilder.conjunction()).thenReturn(predicadoSemFiltro);
    repositorioDevolve(Page.empty());

    Page<VisitanteResponseDTO> resposta = controller.listar(null, PageRequest.of(0, 10));

    assertThat(resposta.getContent()).isEmpty();
    executarSpecificationEntregueAoRepositorio();
    verify(criteriaBuilder, never()).lower(any());
    verify(criteriaBuilder).equal(caminhoStatus, StatusVisitante.ATIVO);
  }

  // ---------- ordenação e paginação ----------

  @Test
  void mantemPaginaETamanhoEOrdenaPorNomeDecrescenteIgnorandoOSortDoCliente() {
    repositorioDevolve(Page.empty());

    controller.listar(null, PageRequest.of(2, 20, Sort.by(Sort.Direction.ASC, "cpf")));

    verify(visitanteRepository).findAll(org.mockito.ArgumentMatchers.<Specification<Visitante>>any(),
        pageableCaptor.capture());
    Pageable usado = pageableCaptor.getValue();
    assertThat(usado.getPageNumber()).isEqualTo(2);
    assertThat(usado.getPageSize()).isEqualTo(20);
    assertThat(usado.getSort().getOrderFor("nome").getDirection()).isEqualTo(Sort.Direction.DESC);
    assertThat(usado.getSort().getOrderFor("cpf")).isNull();
    assertThat(usado.getSort().stream()).hasSize(1);
  }

  // ---------- resposta ----------

  @Test
  void convertePaginaDeVisitantesEmPaginaDeDtosPreservandoOsTotais() {
    Visitante carlos = visitante("Carlos Andrade", "52998224725");
    Visitante ana = visitante("Ana Souza", "11144477735");
    repositorioDevolve(new PageImpl<>(List.of(carlos, ana), PageRequest.of(1, 2), 5));

    Page<VisitanteResponseDTO> resposta = controller.listar(null, PageRequest.of(1, 2));

    assertThat(resposta.getContent()).containsExactly(
        new VisitanteResponseDTO(carlos.getId(), "Carlos Andrade", "52998224725"),
        new VisitanteResponseDTO(ana.getId(), "Ana Souza", "11144477735"));
    assertThat(resposta.getTotalElements()).isEqualTo(5);
    assertThat(resposta.getTotalPages()).isEqualTo(3);
    assertThat(resposta.getNumber()).isEqualTo(1);
    assertThat(resposta.getSize()).isEqualTo(2);
  }

  @Test
  void devolvePaginaVaziaQuandoNaoHaVisitantes() {
    repositorioDevolve(Page.empty());

    Page<VisitanteResponseDTO> resposta = controller.listar("inexistente", PageRequest.of(0, 10));

    assertThat(resposta.getContent()).isEmpty();
    assertThat(resposta.getTotalElements()).isZero();
  }

  // ---------- contrato da rota ----------

  @Test
  void respondeAoGetEOParametroNomeEOpcional() throws NoSuchMethodException {
    Method listar = metodoListar();

    assertThat(listar.getAnnotation(GetMapping.class)).as("método sem @GetMapping").isNotNull();
    RequestParam nome = listar.getParameters()[0].getAnnotation(RequestParam.class);
    assertThat(nome).as("parâmetro nome sem @RequestParam").isNotNull();
    assertThat(nome.required()).isFalse();
  }

  @Test
  void aConsultaEhSomenteLeitura() throws NoSuchMethodException {
    org.springframework.transaction.annotation.Transactional transacao = metodoListar()
        .getAnnotation(org.springframework.transaction.annotation.Transactional.class);

    assertThat(transacao).as("método sem @Transactional").isNotNull();
    assertThat(transacao.readOnly()).isTrue();
  }

  /** A listagem expõe nome e CPF: segue a mesma regra de registrar e inativar. */
  @Test
  void soPorteiroEAdministradorPodemListar() throws NoSuchMethodException {
    PreAuthorize regra = metodoListar().getAnnotation(PreAuthorize.class);

    assertThat(regra).as("método sem @PreAuthorize").isNotNull();
    assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
  }

  private static Method metodoListar() throws NoSuchMethodException {
    return ManterVisitantesController.class.getMethod("listar", String.class, Pageable.class);
  }
}