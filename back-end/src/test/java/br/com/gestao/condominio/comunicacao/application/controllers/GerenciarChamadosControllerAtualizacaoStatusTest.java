package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.ChamadoFabrica;
import br.com.gestao.condominio.comunicacao.application.dtos.AtualizarStatusChamadoRequestDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** feat: adicionar fluxo de atualização de status do chamado */
@ExtendWith(MockitoExtension.class)
class GerenciarChamadosControllerAtualizacaoStatusTest {

    private static final Instant AGORA = Instant.parse("2026-11-12T15:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneId.of("America/Fortaleza"));
    private static final UUID ID = UUID.randomUUID();

    @Mock UsuarioContext usuarioContext;
    @Mock IIdentidadeIntegrationService identidadeService;
    @Mock ChamadoRepository chamadoRepository;

    GerenciarChamadosController controller;

    @BeforeEach
    void preparar() {
        controller = new GerenciarChamadosController(usuarioContext, identidadeService, chamadoRepository, RELOGIO);
    }

    private Chamado chamadoAberto() {
        return ChamadoFabrica.aberto(ChamadoFabrica.unidade("101", "A"), "Vazamento", Instant.parse("2026-11-10T12:00:00Z"));
    }

    // ---- Fase 1: status disponíveis ----

    @Test
    void chamadoAbertoOfereceEmAndamentoECancelado() {
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.of(chamadoAberto()));

        List<StatusChamado> opcoes = controller.consultarStatusDisponiveis(ID);

        assertThat(opcoes).containsExactlyInAnyOrder(StatusChamado.EM_ANDAMENTO, StatusChamado.CANCELADO);
    }

    @Test
    void chamadoEmEstadoFinalNaoOfereceOpcoes() {
        Chamado chamado = chamadoAberto();
        chamado.atualizarStatus(StatusChamado.CANCELADO, AGORA);
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.of(chamado));

        assertThat(controller.consultarStatusDisponiveis(ID)).isEmpty();
    }

    // ---- Fase 2: atualizar ----

    @Test
    void atualizaOStatusGravaOHistoricoComAHoraDoRelogioESalva() {
        Chamado chamado = chamadoAberto();
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.of(chamado));

        ChamadoResponseDTO dto = controller.atualizarStatus(ID, new AtualizarStatusChamadoRequestDTO(StatusChamado.EM_ANDAMENTO));

        assertThat(dto.status()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        assertThat(dto.historico()).hasSize(1);
        assertThat(dto.historico().get(0).statusRegistrado()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        assertThat(dto.historico().get(0).dataAlteracao()).isEqualTo(AGORA);
        verify(chamadoRepository).save(chamado);
    }

    @Test
    void transicaoInvalidaNaoSalvaNemAlteraOChamado() {
        Chamado chamado = chamadoAberto();
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.of(chamado));

        assertThatThrownBy(() -> controller.atualizarStatus(ID, new AtualizarStatusChamadoRequestDTO(StatusChamado.FINALIZADO)))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(chamado.getStatus()).isEqualTo(StatusChamado.ABERTO);
        assertThat(chamado.getHistorico()).isEmpty();
        verify(chamadoRepository, never()).save(any());
    }

    @Test
    void chamadoInexistenteDaNaoEncontradoESemSalvar() {
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.atualizarStatus(ID, new AtualizarStatusChamadoRequestDTO(StatusChamado.EM_ANDAMENTO)))
                .isInstanceOf(RecursoNaoEncontradoException.class);
        verify(chamadoRepository, never()).save(any());
    }

    // ---- só a equipe altera status ----

    @Test
    void soAEquipePodeConsultarEAlterarStatus() throws NoSuchMethodException {
        PreAuthorize consulta = GerenciarChamadosController.class
                .getMethod("consultarStatusDisponiveis", UUID.class).getAnnotation(PreAuthorize.class);
        PreAuthorize alteracao = GerenciarChamadosController.class
                .getMethod("atualizarStatus", UUID.class, AtualizarStatusChamadoRequestDTO.class).getAnnotation(PreAuthorize.class);

        for (PreAuthorize regra : new PreAuthorize[]{consulta, alteracao}) {
            assertThat(regra).as("método sem @PreAuthorize").isNotNull();
            assertThat(regra.value()).contains("PORTEIRO", "SINDICO", "ADMINISTRADOR").doesNotContain("MORADOR");
        }
    }
}
