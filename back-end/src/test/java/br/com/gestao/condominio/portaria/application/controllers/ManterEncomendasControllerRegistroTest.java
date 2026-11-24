package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.portaria.application.controller.ManterEncomendasController;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaRequestDTO;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import br.com.gestao.condominio.portaria.infrastructure.repositories.EncomendaRepositoy;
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
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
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

/** Manter encomendas: registro de encomenda */
@ExtendWith(MockitoExtension.class)
class ManterEncomendasControllerRegistroTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final UUID ID_UNIDADE = UUID.randomUUID();

    private static ValidatorFactory fabricaDeValidadores;
    private static Validator validador;

    @Mock EncomendaRepositoy encomendaRepositoy;
    @Mock IEspacosIntegrationService espacosIntegrationService;
    @Mock IIdentidadeIntegrationService identidadeIntegrationService;
    @Mock UsuarioContext usuarioContext;

    ManterEncomendasController controller;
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
        controller = new ManterEncomendasController(encomendaRepositoy, espacosIntegrationService,
                identidadeIntegrationService, usuarioContext, RELOGIO);
        unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.setId(ID_UNIDADE);
    }

    private void unidadeExiste() {
        when(espacosIntegrationService.buscarUnidadePorId(ID_UNIDADE)).thenReturn(unidade);
    }

    // ---------- comportamento do controlador ----------

    @Test
    void salvaEncomendaPendenteNaUnidadeInformadaComADataDoRelogio() {
        unidadeExiste();

        controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, PorteEncomenda.GRANDE, "Caixa de eletrodoméstico"));

        ArgumentCaptor<Encomenda> salva = ArgumentCaptor.forClass(Encomenda.class);
        verify(encomendaRepositoy).save(salva.capture());
        assertThat(salva.getValue().getUnidadeDestino()).isSameAs(unidade);
        assertThat(salva.getValue().getPorte()).isEqualTo(PorteEncomenda.GRANDE);
        assertThat(salva.getValue().getDescricaoAdicional()).isEqualTo("Caixa de eletrodoméstico");
        assertThat(salva.getValue().getDataRecebimento()).isEqualTo(RELOGIO.instant());
        assertThat(salva.getValue().getStatus()).isEqualTo(StatusEncomenda.PENDENTE);
    }

    @Test
    void respondeCreatedComOsDadosDaEncomendaRegistrada() {
        unidadeExiste();

        ResponseEntity<EncomendaResponseDTO> resposta =
                controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, PorteEncomenda.PEQUENO, "Envelope"));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        EncomendaResponseDTO corpo = resposta.getBody();
        assertThat(corpo).isNotNull();
        assertThat(corpo.unidadeDestinoNome()).isEqualTo("101");
        assertThat(corpo.unidadeDestinoBloco()).isEqualTo("A");
        assertThat(corpo.descricaoAdicional()).isEqualTo("Envelope");
        assertThat(corpo.porte()).isEqualTo(PorteEncomenda.PEQUENO);
        assertThat(corpo.dataRecebimento()).isEqualTo(RELOGIO.instant());
        assertThat(corpo.status()).isEqualTo(StatusEncomenda.PENDENTE);
    }

    @Test
    void porteEDescricaoSaoOpcionais() {
        unidadeExiste();

        ResponseEntity<EncomendaResponseDTO> resposta =
                controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, null, null));

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        ArgumentCaptor<Encomenda> salva = ArgumentCaptor.forClass(Encomenda.class);
        verify(encomendaRepositoy).save(salva.capture());
        assertThat(salva.getValue().getPorte()).isNull();
        assertThat(salva.getValue().getDescricaoAdicional()).isNull();
    }

    @Test
    void unidadeInexistenteNaoSalvaNada() {
        when(espacosIntegrationService.buscarUnidadePorId(ID_UNIDADE))
                .thenThrow(new RecursoNaoEncontradoException("Unidade Habitacional não encontrada"));

        assertThatThrownBy(() -> controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, PorteEncomenda.MEDIO, null)))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Unidade Habitacional não encontrada");
        verify(encomendaRepositoy, never()).save(any());
    }

    @Test
    void unidadeInativaNaoRecebeEncomendaENaoSalvaNada() {
        unidade.inativar(false);
        unidadeExiste();

        assertThatThrownBy(() -> controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, PorteEncomenda.MEDIO, null)))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Não é possível registrar uma encomenda para uma unidade habitacional inativa.");
        verify(encomendaRepositoy, never()).save(any());
    }

    @Test
    void registrarNaoDependeDoUsuarioLogadoNemDeVinculos() {
        unidadeExiste();

        controller.registrar(new EncomendaRequestDTO(ID_UNIDADE, null, null));

        verifyNoInteractions(usuarioContext, identidadeIntegrationService);
    }

    // ---------- contrato da rota ----------

    @Test
    void soPorteiroEAdministradorPodemRegistrar() throws NoSuchMethodException {
        PreAuthorize regra = metodoRegistrar().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
    }

    @Test
    void ocorpoVemDoJsonEEValidado() throws NoSuchMethodException {
        Annotation[] anotacoes = metodoRegistrar().getParameters()[0].getAnnotations();

        assertThat(anotacoes).anyMatch(Valid.class::isInstance);
        assertThat(anotacoes).anyMatch(org.springframework.web.bind.annotation.RequestBody.class::isInstance);
    }

    // ---------- validação do corpo (Bean Validation) ----------

    @Test
    void corpoCompletoEValido() {
        assertThat(validador.validate(new EncomendaRequestDTO(ID_UNIDADE, PorteEncomenda.MEDIO, "Caixa"))).isEmpty();
    }

    @Test
    void soAUnidadeDeDestinoEObrigatoria() {
        assertThat(validador.validate(new EncomendaRequestDTO(ID_UNIDADE, null, null))).isEmpty();
        assertThat(mensagens(new EncomendaRequestDTO(null, PorteEncomenda.MEDIO, "Caixa")))
                .containsExactly("A Unidade Habitacional de destino é obrigatoria");
    }

    @Test
    void descricaoAceitaAte255Caracteres() {
        assertThat(validador.validate(new EncomendaRequestDTO(ID_UNIDADE, null, "a".repeat(255)))).isEmpty();
        assertThat(validador.validate(new EncomendaRequestDTO(ID_UNIDADE, null, "a".repeat(256)))).hasSize(1);
    }

    // ---------- apoio ----------

    private static Method metodoRegistrar() throws NoSuchMethodException {
        return ManterEncomendasController.class.getMethod("registrar", EncomendaRequestDTO.class);
    }

    private static Set<String> mensagens(EncomendaRequestDTO dto) {
        return validador.validate(dto).stream().map(ConstraintViolation::getMessage).collect(Collectors.toSet());
    }
}
