package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoRequestDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** feat: adicionar fluxo de publicação de comunicado */
@ExtendWith(MockitoExtension.class)
class ManterComunicadosControllerPublicacaoTest {

    private static final Instant AGORA = Instant.parse("2026-11-12T15:00:00Z");
    private static final Clock RELOGIO = Clock.fixed(AGORA, ZoneId.of("America/Fortaleza"));

    @Mock(answer = Answers.RETURNS_DEEP_STUBS) UsuarioContext usuarioContext;
    @Mock IIdentidadeIntegrationService identidadeService;
    @Mock ComunicadoRepository comunicadoRepository;
    @Mock Usuario emissor;

    ManterComunicadosController controller;

    @BeforeEach
    void preparar() {
        controller = new ManterComunicadosController(usuarioContext, identidadeService, comunicadoRepository, RELOGIO);
        lenient().when(emissor.getNomeCompleto()).thenReturn("Ricardo Martins");
    }

    @Test
    void publicaComoUsuarioLogadoAtivoComAHoraDoRelogioESalva() {
        UUID usuarioId = UUID.randomUUID();
        when(usuarioContext.obterUsuarioLogado().id()).thenReturn(usuarioId);
        when(identidadeService.buscarUsuarioPorId(usuarioId)).thenReturn(emissor);

        ResponseEntity<ComunicadoResponseDTO> resposta = controller.criar(
                new ComunicadoRequestDTO("  Assembleia geral  ", "  Sábado, às 19h, no salão de festas.  "));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<Comunicado> salvo = ArgumentCaptor.forClass(Comunicado.class);
        verify(comunicadoRepository).save(salvo.capture());
        assertThat(salvo.getValue().getEmissor()).isSameAs(emissor);
        assertThat(salvo.getValue().getTitulo()).isEqualTo("Assembleia geral");
        assertThat(salvo.getValue().getConteudo()).isEqualTo("Sábado, às 19h, no salão de festas.");
        assertThat(salvo.getValue().getStatus()).isEqualTo(StatusComunicado.ATIVO);
        assertThat(salvo.getValue().getDataPublicacao()).isEqualTo(AGORA);

        assertThat(resposta.getBody().titulo()).isEqualTo("Assembleia geral");
        assertThat(resposta.getBody().status()).isEqualTo(StatusComunicado.ATIVO);
        assertThat(resposta.getBody().nomeEmissor()).isEqualTo("Ricardo Martins");
    }

    @Test
    void soSindicoEAdministradorPodemPublicar() throws NoSuchMethodException {
        PreAuthorize regra = ManterComunicadosController.class
                .getMethod("criar", ComunicadoRequestDTO.class).getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("SINDICO", "ADMINISTRADOR").doesNotContain("MORADOR", "PORTEIRO");
    }
}
