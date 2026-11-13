package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.ChamadoFabrica;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** feat: adicionar fluxo de consulta de chamados */
@ExtendWith(MockitoExtension.class)
class GerenciarChamadosControllerConsultaTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final UUID ID = UUID.randomUUID();

    @Mock UsuarioContext usuarioContext;
    @Mock IIdentidadeIntegrationService identidadeService;
    @Mock ChamadoRepository chamadoRepository;

    GerenciarChamadosController controller;

    @BeforeEach
    void preparar() {
        controller = new GerenciarChamadosController(usuarioContext, identidadeService, chamadoRepository, RELOGIO);
    }

    private void logadoComo(Papel papel, UUID usuarioId) {
        when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(usuarioId, papel));
    }

    private Chamado chamadoComHistorico() {
        Chamado chamado = ChamadoFabrica.aberto(ChamadoFabrica.unidade("101", "A"), "Vazamento", Instant.parse("2026-11-10T12:00:00Z"));
        chamado.atualizarStatus(StatusChamado.EM_ANDAMENTO, Instant.parse("2026-11-11T12:00:00Z"));
        return chamado;
    }

    @Test
    void moradorConsultaChamadoDeUmaDasSuasUnidades() {
        UUID usuarioId = UUID.randomUUID();
        Set<UUID> unidadesDoMorador = Set.of(UUID.randomUUID());
        logadoComo(Papel.MORADOR, usuarioId);
        when(identidadeService.buscarIdsUnidadesDoUsuario(usuarioId)).thenReturn(unidadesDoMorador);
        when(chamadoRepository.findDetalheByIdAndUnidadeIdIn(ID, unidadesDoMorador)).thenReturn(Optional.of(chamadoComHistorico()));

        ChamadoResponseDTO dto = controller.buscar(ID);

        assertThat(dto.titulo()).isEqualTo("Vazamento");
        assertThat(dto.status()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        assertThat(dto.historico()).hasSize(1);
        assertThat(dto.historico().get(0).statusRegistrado()).isEqualTo(StatusChamado.EM_ANDAMENTO);
        verify(chamadoRepository, never()).findDetalheById(ID);
    }

    @Test
    void moradorRecebeNaoEncontradoParaChamadoDeOutraUnidade() {
        UUID usuarioId = UUID.randomUUID();
        Set<UUID> unidadesDoMorador = Set.of(UUID.randomUUID());
        logadoComo(Papel.MORADOR, usuarioId);
        when(identidadeService.buscarIdsUnidadesDoUsuario(usuarioId)).thenReturn(unidadesDoMorador);
        when(chamadoRepository.findDetalheByIdAndUnidadeIdIn(ID, unidadesDoMorador)).thenReturn(Optional.empty());

        // chamado alheio responde igual a chamado inexistente, sem revelar que existe
        assertThatThrownBy(() -> controller.buscar(ID)).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(chamadoRepository, never()).findDetalheById(ID);
    }

    @Test
    void equipeConsultaQualquerChamadoSemRestricaoDeUnidade() {
        logadoComo(Papel.PORTEIRO, UUID.randomUUID());
        when(chamadoRepository.findDetalheById(ID)).thenReturn(Optional.of(chamadoComHistorico()));

        ChamadoResponseDTO dto = controller.buscar(ID);

        assertThat(dto.titulo()).isEqualTo("Vazamento");
        verifyNoInteractions(identidadeService);
    }
}
