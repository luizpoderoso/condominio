package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ComunicadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ComunicadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** feat: adicionar fluxo de consulta de comunicado */
@ExtendWith(MockitoExtension.class)
class ManterComunicadosControllerConsultaTest {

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

    private void logadoComo(Papel papel) {
        when(usuarioContext.obterUsuarioLogado().papel()).thenReturn(papel);
    }

    private Comunicado comunicado() {
        return Comunicado.publicar(emissor, "Manutenção dos elevadores", "Segunda, das 9h às 12h.", Instant.parse("2026-11-10T15:00:00Z"));
    }

    // ---- Morador e Porteiro: só ativos ----

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"MORADOR", "PORTEIRO"})
    void comunicadoInativoOuInexistenteDaNaoEncontradoParaMoradorEPorteiro(Papel papel) {
        logadoComo(papel);
        when(comunicadoRepository.findByIdAndStatus(ID, StatusComunicado.ATIVO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.buscar(ID)).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(comunicadoRepository, never()).findById(ID);
    }

    // ---- Síndico e Administrador: qualquer status ----

    @ParameterizedTest
    @EnumSource(value = Papel.class, names = {"SINDICO", "ADMINISTRADOR"})
    void sindicoEAdministradorConsultamTambemComunicadoInativo(Papel papel) {
        logadoComo(papel);
        Comunicado inativo = comunicado();
        inativo.inativar();
        when(comunicadoRepository.findById(ID)).thenReturn(Optional.of(inativo));

        ComunicadoResponseDTO dto = controller.buscar(ID);

        assertThat(dto.status()).isEqualTo(StatusComunicado.INATIVO);
        verify(comunicadoRepository, never()).findByIdAndStatus(ID, StatusComunicado.ATIVO);
    }

}
