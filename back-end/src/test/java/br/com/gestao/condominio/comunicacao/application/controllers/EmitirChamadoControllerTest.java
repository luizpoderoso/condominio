package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.ChamadoFabrica;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoRequestDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.EspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Fluxo de emissão de chamado */
@ExtendWith(MockitoExtension.class)
class EmitirChamadoControllerTest {

    private static final Instant AGORA = Instant.parse("2026-11-12T15:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneId.of("America/Fortaleza"));

    @Mock UsuarioContext usuarioContext;
    @Mock
    IdentidadeIntegrationService identidadeService;
    @Mock
    EspacosIntegrationService espacosService;
    @Mock ChamadoRepository chamadoRepository;

    EmitirChamadoController controller;
    UUID moradorId;
    UnidadeHabitacional unidade;

    @BeforeEach
    void preparar() {
        controller = new EmitirChamadoController(usuarioContext, identidadeService, espacosService, chamadoRepository, RELOGIO);
        moradorId = UUID.randomUUID();
        unidade = ChamadoFabrica.unidade("101", "A");
        unidade.setStatusAtividade(StatusAtividade.ATIVO);
        lenient().when(usuarioContext.obterUsuarioLogado()).thenReturn(new UsuarioAutenticado(moradorId, Papel.MORADOR));
    }

    @Test
    void abreChamadoAbertoSemHistoricoComTextosAparadosEHoraDoRelogio() {
        when(identidadeService.buscarIdsUnidadesDoUsuario(moradorId)).thenReturn(Set.of(unidade.getId()));
        when(espacosService.buscarUnidadePorId(unidade.getId())).thenReturn(unidade);

        ResponseEntity<ChamadoResponseDTO> resposta = controller.emitir(
                new ChamadoRequestDTO(unidade.getId(), "  Vazamento no corredor  ", "  Pingando desde ontem  "));

        ArgumentCaptor<Chamado> salvo = ArgumentCaptor.forClass(Chamado.class);
        verify(chamadoRepository).save(salvo.capture());
        assertThat(salvo.getValue().getUnidade()).isSameAs(unidade);
        assertThat(salvo.getValue().getTitulo()).isEqualTo("Vazamento no corredor");
        assertThat(salvo.getValue().getDescricao()).isEqualTo("Pingando desde ontem");
        assertThat(salvo.getValue().getDataAbertura()).isEqualTo(AGORA);
        assertThat(salvo.getValue().getStatus()).isEqualTo(StatusChamado.ABERTO);   // o chamado nasce aberto
        assertThat(salvo.getValue().getHistorico()).isEmpty();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resposta.getBody().titulo()).isEqualTo("Vazamento no corredor");
        assertThat(resposta.getBody().status()).isEqualTo(StatusChamado.ABERTO);
    }

    @Test
    void naoAbreChamadoParaUnidadeQueNaoEDoMorador() {
        UUID unidadeAlheia = UUID.randomUUID();
        when(identidadeService.buscarIdsUnidadesDoUsuario(moradorId)).thenReturn(Set.of(UUID.randomUUID()));

        // Unidade de outra pessoa responde como inexistente (não revela que existe)
        assertThatThrownBy(() -> controller.emitir(new ChamadoRequestDTO(unidadeAlheia, "Título", "Descrição")))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verifyNoInteractions(espacosService);
        verify(chamadoRepository, never()).save(any());
    }

    @Test
    void naoAbreChamadoParaUnidadeInativa() {
        unidade.setStatusAtividade(StatusAtividade.INATIVO);
        when(identidadeService.buscarIdsUnidadesDoUsuario(moradorId)).thenReturn(Set.of(unidade.getId()));
        when(espacosService.buscarUnidadePorId(unidade.getId())).thenReturn(unidade);

        assertThatThrownBy(() -> controller.emitir(new ChamadoRequestDTO(unidade.getId(), "Título", "Descrição")))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(chamadoRepository, never()).save(any());
    }

    @Test
    void soMoradorPodeEmitirChamado() throws NoSuchMethodException {
        PreAuthorize regra = EmitirChamadoController.class
                .getMethod("emitir", ChamadoRequestDTO.class).getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("MORADOR")
                .doesNotContain("PORTEIRO", "SINDICO", "ADMINISTRADOR");
    }
}
