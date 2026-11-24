package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.core.interfaces.FinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Manter usuários: listagem de usuários (GET /usuarios) */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings({"unchecked", "rawtypes"})
class ManterUsuariosControllerListagemTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));

    @Mock UsuarioRepository usuarioRepository;
    @Mock UsuarioContext usuarioContext;
    @Mock SessaoRepository sessaoRepository;
    @Mock
    FinancasIntegrationService financasIntegrationService;
    @Mock PasswordEncoder encoder;
    @Captor ArgumentCaptor<Specification<Usuario>> specCaptor;
    @Captor ArgumentCaptor<Pageable> pageableCaptor;

    private static final Pageable PRIMEIRA_PAGINA = PageRequest.of(0, 10);

    ManterUsuariosController controller;

    // Critérios falsos para executar a Specification enviada ao repositório
    Root<Usuario> root;
    CriteriaBuilder criteriaBuilder;
    Path<Object> caminhoNome;
    Path<Object> caminhoStatus;
    Join<Object, Object> joinPapeis;
    Path<Object> caminhoPapel;

    @BeforeEach
    void preparar() {
        controller = new ManterUsuariosController(usuarioContext, usuarioRepository, sessaoRepository, financasIntegrationService, encoder, RELOGIO);
        lenient().when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.SINDICO));
        lenient().when(usuarioRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        root = mock(Root.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        caminhoNome = mock(Path.class);
        caminhoStatus = mock(Path.class);
        caminhoPapel = mock(Path.class);
        lenient().when(root.get("nomeCompleto")).thenReturn(caminhoNome);
        lenient().when(root.get("status")).thenReturn(caminhoStatus);

        joinPapeis = mock(Join.class);
        caminhoPapel = mock(Path.class);
        lenient().when(root.join("papeis")).thenReturn((Join) joinPapeis);
        lenient().when(joinPapeis.get("papel")).thenReturn(caminhoPapel);
    }

    private Usuario usuario(String nome) {
        Usuario usuario = new Usuario(nome, nome.toLowerCase().replace(" ", ".") + "@email.com",
                "12345678909", LocalDate.of(1990, 5, 20), "hash", LocalDate.now(RELOGIO));
        usuario.setId(UUID.randomUUID());
        return usuario;
    }

    /** Captura a Specification enviada ao repositório e a executa contra os critérios falsos. */
    private void executarSpecificationEnviada() {
        verify(usuarioRepository).findAll(specCaptor.capture(), pageableCaptor.capture());
        specCaptor.getValue().toPredicate(root, mock(CriteriaQuery.class), criteriaBuilder);
    }

    private void assertFiltrouPorNome(String padraoEsperado) {
        verify(criteriaBuilder).like(any(), eq(padraoEsperado));
    }

    private void assertNaoFiltrouPorNome() {
        verify(criteriaBuilder, never()).like(any(), anyString());
    }

    private void assertFiltrouPorStatus(StatusUsuario status) {
        verify(criteriaBuilder).equal(caminhoStatus, status);
    }

    private void assertNaoFiltrouPorStatus() {
        verify(criteriaBuilder, never()).equal(eq(caminhoStatus), any(Object.class));
    }

    private void assertFiltrouPorPapel(Papel papel) {
        verify(criteriaBuilder).equal(caminhoPapel, papel);
    }

    private void assertNaoFiltrouPorPapel() {
        verify(root, never()).join(anyString());
        verify(criteriaBuilder, never()).equal(eq(caminhoPapel), any(Object.class));
    }

    @Test
    @DisplayName("Deve ordenar a listagem por nome completo, desempatando pelo id")
    void deveOrdenarPorNomeCompleto() {
        controller.listarUsuarios(null, null, null, PRIMEIRA_PAGINA);

        verify(usuarioRepository).findAll(any(Specification.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by("nomeCompleto", "id"));
    }

    @Test
    @DisplayName("Deve repassar a página e o tamanho pedidos, ignorando a ordenação do cliente")
    void deveRepassarPaginaETamanhoIgnorandoOrdenacaoDoCliente() {
        controller.listarUsuarios(null, null, null, PageRequest.of(2, 20, Sort.by(Sort.Direction.DESC, "email")));

        verify(usuarioRepository).findAll(any(Specification.class), pageableCaptor.capture());
        Pageable enviada = pageableCaptor.getValue();
        assertThat(enviada.getPageNumber()).isEqualTo(2);
        assertThat(enviada.getPageSize()).isEqualTo(20);
        assertThat(enviada.getSort()).isEqualTo(Sort.by("nomeCompleto", "id"));
    }

    @Test
    @DisplayName("Sem parâmetros, não deve aplicar nenhum filtro")
    void semParametrosNaoAplicaFiltros() {
        controller.listarUsuarios(null, null, null, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertNaoFiltrouPorNome();
        assertNaoFiltrouPorStatus();
        assertNaoFiltrouPorPapel();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @DisplayName("Busca vazia ou só com espaços deve ser ignorada")
    void buscaEmBrancoEhIgnorada(String busca) {
        controller.listarUsuarios(busca, null, null, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertNaoFiltrouPorNome();
    }

    @Test
    @DisplayName("Deve filtrar por nome quando a busca for informada")
    void deveFiltrarPorNome() {
        controller.listarUsuarios("Maria", null, null, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertFiltrouPorNome("%maria%");
        assertNaoFiltrouPorStatus();
    }

    @ParameterizedTest
    @EnumSource(StatusUsuario.class)
    @DisplayName("Deve filtrar por status quando o status for informado")
    void deveFiltrarPorStatus(StatusUsuario status) {
        controller.listarUsuarios(null, status, null, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertFiltrouPorStatus(status);
        assertNaoFiltrouPorNome();
    }

    @Test
    @DisplayName("Deve aplicar busca e status juntos")
    void deveAplicarBuscaEStatusJuntos() {
        controller.listarUsuarios("Maria", StatusUsuario.ATIVO, null, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertFiltrouPorNome("%maria%");
        assertFiltrouPorStatus(StatusUsuario.ATIVO);
        assertNaoFiltrouPorPapel();
    }

    @ParameterizedTest
    @EnumSource(Papel.class)
    @DisplayName("Deve filtrar por papel quando o papel for informado")
    void deveFiltrarPorPapel(Papel papel) {
        controller.listarUsuarios(null, null, papel, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertFiltrouPorPapel(papel);
        assertNaoFiltrouPorNome();
        assertNaoFiltrouPorStatus();
    }

    @Test
    @DisplayName("Deve aplicar busca, status e papel juntos")
    void deveAplicarBuscaStatusEPapelJuntos() {
        controller.listarUsuarios("Maria", StatusUsuario.ATIVO, Papel.MORADOR, PRIMEIRA_PAGINA);

        executarSpecificationEnviada();
        assertFiltrouPorNome("%maria%");
        assertFiltrouPorStatus(StatusUsuario.ATIVO);
        assertFiltrouPorPapel(Papel.MORADOR);
    }

    @Test
    @DisplayName("Deve devolver os usuários na ordem do repositório, sem os papéis")
    void deveConverterUsuariosParaDTOSemPapeis() {
        Usuario ana = usuario("Ana Souza");
        Usuario bruno = usuario("Bruno Lima");
        when(usuarioRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(ana, bruno)));

        List<UsuarioDTO> resposta = controller.listarUsuarios(null, null, null, PRIMEIRA_PAGINA).getContent();

        assertThat(resposta).extracting(UsuarioDTO::id).containsExactly(ana.getId(), bruno.getId());
        assertThat(resposta.get(0).nomeCompleto()).isEqualTo("Ana Souza");
        assertThat(resposta.get(0).email()).isEqualTo(ana.getEmail());
        assertThat(resposta.get(0).cpf()).isEqualTo(ana.getCpf());
        assertThat(resposta.get(0).dataNascimento()).isEqualTo(ana.getDataNascimento());
        assertThat(resposta).allSatisfy(dto -> assertThat(dto.papeis()).isEqualTo(Optional.empty()));
    }

    @Test
    @DisplayName("Deve devolver lista vazia quando nenhum usuário for encontrado")
    void deveDevolverListaVazia() {
        assertThat(controller.listarUsuarios("Inexistente", null, null, PRIMEIRA_PAGINA).getContent()).isEmpty();
    }

    @Test
    @DisplayName("Porteiro deve filtrar a listagem pelo papel de morador")
    void porteiroFiltraListagemPorPapelMorador() {
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.PORTEIRO));
        Join joinPapeis = mock(Join.class);
        when(root.join("papeis")).thenReturn(joinPapeis);
        when(joinPapeis.get("papel")).thenReturn(caminhoPapel);

        controller.listarUsuarios(null, null, null, PRIMEIRA_PAGINA);
        executarSpecificationEnviada();

        verify(criteriaBuilder).equal(caminhoPapel, Papel.MORADOR);
    }
}
