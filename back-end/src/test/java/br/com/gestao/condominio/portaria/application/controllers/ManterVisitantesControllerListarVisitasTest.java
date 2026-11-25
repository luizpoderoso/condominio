package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.portaria.application.controller.ManterVisitantesController;
import br.com.gestao.condominio.portaria.application.dtos.VisitaResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visita;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/** Registrar visita: listagem das visitas de um visitante */
@ExtendWith(MockitoExtension.class)
class ManterVisitantesControllerListarVisitasTest {

    private static final UUID ID_VISITANTE = UUID.randomUUID();

    @Mock VisitanteRepository visitanteRepository;

    ManterVisitantesController controller;
    Visitante visitante;
    UnidadeHabitacional u101;
    UnidadeHabitacional u202;

    @BeforeEach
    void preparar() {
        controller = new ManterVisitantesController(visitanteRepository);
        visitante = Visitante.registrar("Carlos Andrade", "12345678909");
        visitante.setId(ID_VISITANTE);
        u101 = UnidadeHabitacional.cadastrar("101", "A");
        u202 = UnidadeHabitacional.cadastrar("202", "B");
    }

    private void visitanteExiste() {
        when(visitanteRepository.findById(ID_VISITANTE)).thenReturn(Optional.of(visitante));
    }

    /** Registra a visita no visitante (como o domínio faz) e lhe dá um id, já que não há banco aqui. */
    private Visita visita(UnidadeHabitacional unidade, String instante, long sequencia) {
        Visita visita = visitante.registrarVisita(unidade, Instant.parse(instante));
        visita.setId(new UUID(0, sequencia));
        return visita;
    }

    private static VisitaResponseDTO dto(Visita visita) {
        return VisitaResponseDTO.de(visita);
    }

    // ---------- ordenação e conversão ----------

    @Test
    void listaDaVisitaMaisRecenteParaAMaisAntigaConvertendoParaDto() {
        Visita antiga = visita(u101, "2026-11-10T10:00:00Z", 1);
        Visita recente = visita(u202, "2026-11-12T09:00:00Z", 2);
        Visita intermediaria = visita(u101, "2026-11-11T08:00:00Z", 3);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(0, 10));

        assertThat(resposta.getContent()).containsExactly(dto(recente), dto(intermediaria), dto(antiga));
        VisitaResponseDTO primeira = resposta.getContent().get(0);
        assertThat(primeira.id()).isEqualTo(recente.getId());
        assertThat(primeira.nomeUnidade()).isEqualTo("202");
        assertThat(primeira.blocoUnidade()).isEqualTo("B");
        assertThat(primeira.dataEHoraVisita()).isEqualTo(Instant.parse("2026-11-12T09:00:00Z"));
    }

    @Test
    void naDataIgualDesempataPeloIdDecrescente() {
        Visita primeira = visita(u101, "2026-11-12T09:00:00Z", 1);
        Visita segunda = visita(u101, "2026-11-12T09:00:00Z", 2);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(0, 10));

        assertThat(resposta.getContent()).containsExactly(dto(segunda), dto(primeira));
    }

    @Test
    void ignoraAOrdenacaoPedidaPeloCliente() {
        Visita antiga = visita(u101, "2026-11-10T10:00:00Z", 1);
        Visita recente = visita(u101, "2026-11-12T10:00:00Z", 2);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "dataEHoraVisita")));

        assertThat(resposta.getContent()).containsExactly(dto(recente), dto(antiga));
    }

    // ---------- paginação ----------

    @Test
    void paginaOResultadoEPreservaOsTotais() {
        visita(u101, "2026-11-01T10:00:00Z", 1);
        Visita v2 = visita(u101, "2026-11-02T10:00:00Z", 2);
        Visita v3 = visita(u101, "2026-11-03T10:00:00Z", 3);
        visita(u101, "2026-11-04T10:00:00Z", 4);
        visita(u101, "2026-11-05T10:00:00Z", 5);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(1, 2));

        assertThat(resposta.getContent()).containsExactly(dto(v3), dto(v2));
        assertThat(resposta.getTotalElements()).isEqualTo(5);
        assertThat(resposta.getTotalPages()).isEqualTo(3);
        assertThat(resposta.getNumber()).isEqualTo(1);
        assertThat(resposta.getSize()).isEqualTo(2);
    }

    @Test
    void ultimaPaginaPodeTerMenosItens() {
        visita(u101, "2026-11-01T10:00:00Z", 1);
        visita(u101, "2026-11-02T10:00:00Z", 2);
        Visita maisAntiga = visita(u101, "2026-10-31T10:00:00Z", 3);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(1, 2));

        assertThat(resposta.getContent()).containsExactly(dto(maisAntiga));
        assertThat(resposta.getTotalElements()).isEqualTo(3);
    }

    @Test
    void paginaAlemDoFimDevolveListaVaziaMantendoOTotal() {
        visita(u101, "2026-11-01T10:00:00Z", 1);
        visita(u101, "2026-11-02T10:00:00Z", 2);
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(5, 2));

        assertThat(resposta.getContent()).isEmpty();
        assertThat(resposta.getTotalElements()).isEqualTo(2);
    }

    @Test
    void visitanteSemVisitasDevolvePaginaVazia() {
        visitanteExiste();

        Page<VisitaResponseDTO> resposta = controller.listarVisitas(ID_VISITANTE, PageRequest.of(0, 10));

        assertThat(resposta.getContent()).isEmpty();
        assertThat(resposta.getTotalElements()).isZero();
    }

    // ---------- erros e escopo ----------

    @Test
    void visitanteInexistenteDaNaoEncontrado() {
        when(visitanteRepository.findById(ID_VISITANTE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.listarVisitas(ID_VISITANTE, PageRequest.of(0, 10)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Visitante não encontrado");
    }

    @Test
    void soConsultaOVisitanteSolicitado() {
        visitanteExiste();

        controller.listarVisitas(ID_VISITANTE, PageRequest.of(0, 10));

        verify(visitanteRepository).findById(ID_VISITANTE);
        verifyNoMoreInteractions(visitanteRepository);
    }

    // ---------- contrato da rota ----------

    @Test
    void respondeAoGetEmVisitasDoVisitante() throws NoSuchMethodException {
        Method metodo = metodoListarVisitas();

        GetMapping rota = AnnotatedElementUtils.findMergedAnnotation(metodo, GetMapping.class);
        assertThat(rota).as("método sem @GetMapping").isNotNull();
        assertThat(Arrays.asList(rota.path())).contains("/{id}/visitas");
        assertThat(metodo.getParameters()[0].getAnnotation(PathVariable.class)).as("id sem @PathVariable").isNotNull();
    }

    @Test
    void aConsultaEhSomenteLeitura() throws NoSuchMethodException {
        Transactional transacao = metodoListarVisitas().getAnnotation(Transactional.class);

        assertThat(transacao).as("método sem @Transactional").isNotNull();
        assertThat(transacao.readOnly()).isTrue();
    }

    @Test
    void soPorteiroEAdministradorPodemListarAsVisitas() throws NoSuchMethodException {
        PreAuthorize regra = metodoListarVisitas().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
    }

    private static Method metodoListarVisitas() throws NoSuchMethodException {
        return ManterVisitantesController.class.getMethod("listarVisitas", UUID.class, Pageable.class);
    }
}
