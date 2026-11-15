package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.portaria.application.controller.RegistrarVisitaController;
import br.com.gestao.condominio.portaria.application.dtos.VisitaRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.VisitaResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Visita;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** feat: registrar visita - registro de visita de um visitante a uma unidade */
@ExtendWith(MockitoExtension.class)
class RegistrarVisitaControllerTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final UUID ID_VISITANTE = UUID.randomUUID();
    private static final UUID ID_UNIDADE = UUID.randomUUID();

    private static ValidatorFactory fabricaDeValidadores;
    private static Validator validador;

    @Mock VisitanteRepository visitanteRepository;
    @Mock IEspacosIntegrationService espacosIntegrationService;

    RegistrarVisitaController controller;
    Visitante visitante;
    UnidadeHabitacional unidade;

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
        controller = new RegistrarVisitaController(visitanteRepository, espacosIntegrationService, RELOGIO);
        visitante = Visitante.registrar("Carlos Andrade", "12345678909");
        visitante.setId(ID_VISITANTE);
        unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.setId(ID_UNIDADE);
    }

    private void visitanteExiste() {
        when(visitanteRepository.findById(ID_VISITANTE)).thenReturn(Optional.of(visitante));
    }

    private void unidadeExiste() {
        when(espacosIntegrationService.buscarUnidadePorId(ID_UNIDADE)).thenReturn(unidade);
    }

    private ResponseEntity<VisitaResponseDTO> registrar() {
        return controller.registrar(new VisitaRequestDTO(ID_UNIDADE, ID_VISITANTE));
    }

    // ---------- comportamento do controlador ----------

    @Test
    void registraAVisitaNaUnidadeInformadaComADataDoRelogioESalvaOVisitante() {
        visitanteExiste();
        unidadeExiste();

        registrar();

        assertThat(visitante.getVisitas()).hasSize(1);
        Visita visita = visitante.getVisitas().get(0);
        assertThat(visita.getVisitante()).isSameAs(visitante);
        assertThat(visita.getUnidadeDestino()).isSameAs(unidade);
        assertThat(visita.getDataEHoraVisita()).isEqualTo(RELOGIO.instant());
        verify(visitanteRepository).save(visitante);
    }

    @Test
    void respondeCreatedComOsDadosDaVisitaRegistrada() {
        visitanteExiste();
        unidadeExiste();

        ResponseEntity<VisitaResponseDTO> resposta = registrar();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        VisitaResponseDTO corpo = resposta.getBody();
        assertThat(corpo).isNotNull();
        assertThat(corpo.nomeUnidade()).isEqualTo("101");
        assertThat(corpo.blocoUnidade()).isEqualTo("A");
        assertThat(corpo.dataEHoraVisita()).isEqualTo(RELOGIO.instant());
    }

    @Test
    void ummesmoVisitantePodeTerVariasVisitas() {
        visitanteExiste();
        unidadeExiste();

        registrar();
        registrar();

        assertThat(visitante.getVisitas()).hasSize(2);
    }

    @Test
    void visitanteInexistenteNaoConsultaAUnidadeNemSalvaNada() {
        when(visitanteRepository.findById(ID_VISITANTE)).thenReturn(Optional.empty());

        assertThatThrownBy(this::registrar)
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Visitante não encontrado");
        verifyNoInteractions(espacosIntegrationService);
        verify(visitanteRepository, never()).save(any());
    }

    @Test
    void unidadeInexistenteNaoRegistraVisitaNemSalvaNada() {
        visitanteExiste();
        when(espacosIntegrationService.buscarUnidadePorId(ID_UNIDADE))
                .thenThrow(new RecursoNaoEncontradoException("Unidade Habitacional não encontrada"));

        assertThatThrownBy(this::registrar)
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Unidade Habitacional não encontrada");
        assertThat(visitante.getVisitas()).isEmpty();
        verify(visitanteRepository, never()).save(any());
    }

    @Test
    void unidadeInativaNaoRecebeVisitaENaoSalvaNada() {
        unidade.setStatusAtividade(StatusAtividade.INATIVO);
        visitanteExiste();
        unidadeExiste();

        assertThatThrownBy(this::registrar)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possivel registrar a visita de uma Unidade Habitacional inativa");
        assertThat(visitante.getVisitas()).isEmpty();
        verify(visitanteRepository, never()).save(any());
    }

    @Test
    void visitanteInativoNaoPodeTerVisitaRegistradaENadaEhSalvo() {
        visitante.inativar();
        visitanteExiste();
        unidadeExiste();

        assertThatThrownBy(this::registrar)
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possivel registrar a visita de um visitante inativo");
        assertThat(visitante.getVisitas()).isEmpty();
        verify(visitanteRepository, never()).save(any());
    }

    // ---------- contrato da rota ----------

    @Test
    void soPorteiroEAdministradorPodemRegistrar() throws NoSuchMethodException {
        PreAuthorize regra = metodoRegistrar().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
    }

    @Test
    void respondeAoPostEmVisitaEEhTransacionalDeEscrita() throws NoSuchMethodException {
        Method metodo = metodoRegistrar();

        assertThat(metodo.getAnnotation(PostMapping.class)).as("método sem @PostMapping").isNotNull();
        RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(RegistrarVisitaController.class, RequestMapping.class);
        assertThat(base).isNotNull();
        assertThat(Arrays.asList(base.path())).containsExactly("/visita");
        Transactional transacao = metodo.getAnnotation(Transactional.class);
        assertThat(transacao).as("método sem @Transactional").isNotNull();
        assertThat(transacao.readOnly()).isFalse();
    }

    @Test
    void ocorpoVemDoJsonEEValidado() throws NoSuchMethodException {
        Annotation[] anotacoes = metodoRegistrar().getParameters()[0].getAnnotations();

        assertThat(anotacoes).anyMatch(Valid.class::isInstance);
        assertThat(anotacoes).anyMatch(RequestBody.class::isInstance);
    }

    // ---------- validação do corpo (Bean Validation) ----------

    @Test
    void corpoCompletoEValido() {
        assertThat(validador.validate(new VisitaRequestDTO(ID_UNIDADE, ID_VISITANTE))).isEmpty();
    }

    @Test
    void aUnidadeEOVisitanteSaoObrigatorios() {
        assertThat(mensagens(new VisitaRequestDTO(null, ID_VISITANTE)))
                .containsExactly("A Unidade Habitacional é obrigatória");
        assertThat(mensagens(new VisitaRequestDTO(ID_UNIDADE, null)))
                .containsExactly("O Visitante é obrigatório");
        assertThat(mensagens(new VisitaRequestDTO(null, null)))
                .containsExactlyInAnyOrder("A Unidade Habitacional é obrigatória", "O Visitante é obrigatório");
    }

    // ---------- apoio ----------

    private static Method metodoRegistrar() throws NoSuchMethodException {
        return RegistrarVisitaController.class.getMethod("registrar", VisitaRequestDTO.class);
    }

    private static Set<String> mensagens(VisitaRequestDTO dto) {
        return validador.validate(dto).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }
}
