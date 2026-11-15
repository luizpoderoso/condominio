package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.portaria.application.controller.ManterVisitantesController;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitanteResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import br.com.gestao.condominio.portaria.infrastructure.repositories.VisitanteRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/** feat: manter visitantes - registro de visitante */
@ExtendWith(MockitoExtension.class)
class ManterVisitantesControllerRegistroTest {

    private static final String CPF = "12345678909";

    private static ValidatorFactory fabricaDeValidadores;
    private static Validator validador;

    @Mock
    VisitanteRepository visitanteRepository;

    ManterVisitantesController controller;

    @BeforeAll
    static void criarValidador() {
        fabricaDeValidadores = Validation.buildDefaultValidatorFactory();
        validador = fabricaDeValidadores.getValidator();
    }

    @AfterAll
    static void fecharValidador() {
        fabricaDeValidadores.close();
    }

    @BeforeEach
    void preparar() {
        controller = new ManterVisitantesController(visitanteRepository);
    }

    // ---------- comportamento do controlador ----------

    @Test
    void registraOVisitanteAtivoESalva() {
        controller.registrar(new VisitanteRequestDTO("Carlos Andrade", CPF));

        ArgumentCaptor<Visitante> salvo = ArgumentCaptor.forClass(Visitante.class);
        verify(visitanteRepository).save(salvo.capture());
        verifyNoMoreInteractions(visitanteRepository);

        assertThat(salvo.getValue().getNome()).isEqualTo("Carlos Andrade");
        assertThat(salvo.getValue().getCpf()).isEqualTo(CPF);
        assertThat(salvo.getValue().getStatus()).isEqualTo(StatusVisitante.ATIVO);
    }

    @Test
    void respondeCreatedComOsDadosDoVisitanteRegistrado() {
        ResponseEntity<VisitanteResponseDTO> resposta = controller
                .registrar(new VisitanteRequestDTO("Carlos Andrade", CPF));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resposta.getBody()).isNotNull();
        assertThat(resposta.getBody().nome()).isEqualTo("Carlos Andrade");
        assertThat(resposta.getBody().cpf()).isEqualTo(CPF);
    }

    // ---------- contrato da rota ----------

    @Test
    void soPorteiroEAdministradorPodemRegistrar() throws NoSuchMethodException {
        PreAuthorize regra = metodoRegistrar().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
    }

    @Test
    void ocorpoDaRequisicaoEValidado() throws NoSuchMethodException {
        assertThat(anotacoesDoParametro()).anyMatch(Valid.class::isInstance);
    }

    /**
     * O controlador importa
     * {@code io.swagger.v3.oas.annotations.parameters.RequestBody} (só
     * documentação).
     * Sem o {@code org.springframework.web.bind.annotation.RequestBody} o Spring
     * não lê o JSON do corpo.
     */
    @Test
    void ocorpoVemDoJsonDaRequisicao() throws NoSuchMethodException {
        assertThat(anotacoesDoParametro())
                .anyMatch(org.springframework.web.bind.annotation.RequestBody.class::isInstance);
    }

    // ---------- validação do corpo (Bean Validation) ----------

    @Test
    void corpoCompletoEValido() {
        assertThat(validador.validate(new VisitanteRequestDTO("Carlos Andrade", CPF))).isEmpty();
    }

    @Test
    void nomeEmBrancoOuNuloEInvalido() {
        assertThat(mensagens(new VisitanteRequestDTO("   ", CPF)))
                .containsExactly("O nome do visitante é obrigatorio");
        assertThat(mensagens(new VisitanteRequestDTO(null, CPF)))
                .containsExactly("O nome do visitante é obrigatorio");
    }

    @Test
    void nomeComMaisDe120CaracteresEInvalido() {
        assertThat(mensagens(new VisitanteRequestDTO("a".repeat(121), CPF)))
                .containsExactly("O nome deve ter no maximo 120 caracteres");
    }

    @Test
    void nomeComExatamente120CaracteresEValido() {
        assertThat(validador.validate(new VisitanteRequestDTO("a".repeat(120), CPF))).isEmpty();
    }

    @Test
    void cpfEmBrancoOuNuloEInvalido() {
        assertThat(validador.validate(new VisitanteRequestDTO("Carlos Andrade", " "))).isNotEmpty();
        assertThat(validador.validate(new VisitanteRequestDTO("Carlos Andrade", null))).isNotEmpty();
    }

    // ---------- apoio ----------

    private static Method metodoRegistrar() throws NoSuchMethodException {
        return ManterVisitantesController.class.getMethod("registrar", VisitanteRequestDTO.class);
    }

    private static Annotation[] anotacoesDoParametro() throws NoSuchMethodException {
        return metodoRegistrar().getParameters()[0].getAnnotations();
    }

    private static Set<String> mensagens(VisitanteRequestDTO dto) {
        return validador.validate(dto).stream()
                .map(ConstraintViolation::getMessage)
                .collect(java.util.stream.Collectors.toSet());
    }
}
