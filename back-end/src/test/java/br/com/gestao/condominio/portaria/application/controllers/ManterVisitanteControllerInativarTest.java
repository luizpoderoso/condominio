package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.portaria.application.controller.ManterVisitantesController;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** feat: manter visitantes - inativação de visitante */
@ExtendWith(MockitoExtension.class)
class ManterVisitanteControllerInativarTest {

  private static final UUID ID = UUID.randomUUID();

  @Mock
  VisitanteRepository visitanteRepository;

  ManterVisitantesController controller;

  @BeforeEach
  void preparar() {
    controller = new ManterVisitantesController(visitanteRepository);
  }

  private Visitante visitanteAtivo() {
    Visitante visitante = Visitante.registrar("Carlos Andrade", "12345678909");
    visitante.setId(ID);
    return visitante;
  }

  @Test
  void inativaOVisitanteESalva() {
    Visitante visitante = visitanteAtivo();
    when(visitanteRepository.findById(ID)).thenReturn(Optional.of(visitante));

    controller.inativar(ID);

    assertThat(visitante.getStatus()).isEqualTo(StatusVisitante.INATIVO);
    verify(visitanteRepository).save(visitante);
  }

  @Test
  void respondeOkComOsDadosDoVisitante() {
    when(visitanteRepository.findById(ID)).thenReturn(Optional.of(visitanteAtivo()));

    ResponseEntity<VisitanteResponseDTO> resposta = controller.inativar(ID);

    assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).isNotNull();
    assertThat(resposta.getBody().id()).isEqualTo(ID);
    assertThat(resposta.getBody().nome()).isEqualTo("Carlos Andrade");
    assertThat(resposta.getBody().cpf()).isEqualTo("12345678909");
  }

  @Test
  void visitanteInexistenteDaNaoEncontradoESemSalvar() {
    when(visitanteRepository.findById(ID)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> controller.inativar(ID))
        .isInstanceOf(RecursoNaoEncontradoException.class)
        .hasMessage("Visitante não encontrado");
    verify(visitanteRepository, never()).save(any());
  }

  @Test
  void inativarDeNovoUmVisitanteJaInativoDaConflitoESemSalvar() {
    Visitante jaInativo = visitanteAtivo();
    jaInativo.inativar();
    when(visitanteRepository.findById(ID)).thenReturn(Optional.of(jaInativo));

    assertThatThrownBy(() -> controller.inativar(ID))
        .isInstanceOf(ConflitoException.class)
        .hasMessage("O visitante já está inativo");
    verify(visitanteRepository, never()).save(any());
  }

  @Test
  void soPorteiroEAdministradorPodemInativar() throws NoSuchMethodException {
    PreAuthorize regra = ManterVisitantesController.class
        .getMethod("inativar", UUID.class).getAnnotation(PreAuthorize.class);

    assertThat(regra).as("método sem @PreAuthorize").isNotNull();
    assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
  }
}