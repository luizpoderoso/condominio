package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** feat: adicionar fluxo de inativação de comunicado */
@ExtendWith(MockitoExtension.class)
class ManterComunicadosControllerInativacaoTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final UUID ID = UUID.randomUUID();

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

    private Comunicado comunicadoAtivo() {
        return Comunicado.publicar(emissor, "Manutenção dos elevadores", "Segunda, das 9h às 12h.", Instant.parse("2026-11-10T15:00:00Z"));
    }

    @Test
    void inativaOComunicadoESalva() {
        Comunicado comunicado = comunicadoAtivo();
        when(comunicadoRepository.findById(ID)).thenReturn(Optional.of(comunicado));

        ComunicadoResponseDTO dto = controller.inativar(ID);

        assertThat(comunicado.getStatus()).isEqualTo(StatusComunicado.INATIVO);
        assertThat(dto.status()).isEqualTo(StatusComunicado.INATIVO);
        verify(comunicadoRepository).save(comunicado);
    }

    @Test
    void qualquerSindicoInativaComunicadoDeOutroEmissor() {
        // Regra da especificação: Síndico e Administrador inativam QUALQUER comunicado, não só os próprios.
        // O controlador não compara o emissor com o usuário logado.
        Comunicado deOutroEmissor = comunicadoAtivo();
        when(comunicadoRepository.findById(ID)).thenReturn(Optional.of(deOutroEmissor));

        controller.inativar(ID);

        assertThat(deOutroEmissor.getStatus()).isEqualTo(StatusComunicado.INATIVO);
        verifyNoInteractions(usuarioContext);
    }

    @Test
    void inativarDeNovoUmComunicadoJaInativoDaConflitoESemSalvar() {
        Comunicado jaInativo = comunicadoAtivo();
        jaInativo.inativar();
        when(comunicadoRepository.findById(ID)).thenReturn(Optional.of(jaInativo));

        assertThatThrownBy(() -> controller.inativar(ID)).isInstanceOf(ConflitoException.class);
        verify(comunicadoRepository, never()).save(any());
    }

    @Test
    void soSindicoEAdministradorPodemInativar() throws NoSuchMethodException {
        PreAuthorize regra = ManterComunicadosController.class
                .getMethod("inativar", UUID.class).getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("SINDICO", "ADMINISTRADOR").doesNotContain("MORADOR", "PORTEIRO");
    }
}
