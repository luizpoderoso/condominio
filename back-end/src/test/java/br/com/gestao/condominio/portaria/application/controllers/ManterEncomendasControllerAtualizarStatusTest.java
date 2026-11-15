package br.com.gestao.condominio.portaria.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.portaria.application.controller.ManterEncomendasController;
import br.com.gestao.condominio.portaria.application.dtos.EncomendaResponseDTO;
import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import br.com.gestao.condominio.portaria.domain.enums.StatusEncomenda;
import br.com.gestao.condominio.portaria.infrastructure.repositories.EncomendaRepositoy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** feat: manter encomendas - atualização de status da encomenda */
@ExtendWith(MockitoExtension.class)
class ManterEncomendasControllerAtualizarStatusTest {

    private static final Clock RELOGIO = Clock.fixed(Instant.parse("2026-11-12T15:00:00Z"), ZoneId.of("America/Fortaleza"));
    private static final UUID ID = UUID.randomUUID();

    @Mock EncomendaRepositoy encomendaRepositoy;
    @Mock IEspacosIntegrationService espacosIntegrationService;
    @Mock IIdentidadeIntegrationService identidadeIntegrationService;
    @Mock UsuarioContext usuarioContext;

    ManterEncomendasController controller;

    @BeforeEach
    void preparar() {
        controller = new ManterEncomendasController(encomendaRepositoy, espacosIntegrationService,
                identidadeIntegrationService, usuarioContext, RELOGIO);
    }

    /** Encomenda já persistida, no status informado (o registro sempre a cria PENDENTE). */
    private static Encomenda encomendaCom(StatusEncomenda status) {
        UnidadeHabitacional unidade = UnidadeHabitacional.cadastrar("101", "A");
        unidade.setId(UUID.randomUUID());
        Encomenda encomenda = Encomenda.registrar(unidade, "Caixa de eletrodoméstico", PorteEncomenda.GRANDE, RELOGIO.instant());
        encomenda.setId(ID);
        encomenda.setStatus(status);
        return encomenda;
    }

    private void encomendaExiste(Encomenda encomenda) {
        when(encomendaRepositoy.findById(ID)).thenReturn(Optional.of(encomenda));
    }

    // ---------- comportamento do controlador ----------

    @ParameterizedTest
    @EnumSource(value = StatusEncomenda.class, names = { "ENTREGUE", "CANCELADA" })
    void encomendaPendenteRecebeONovoStatusEEhSalva(StatusEncomenda novoStatus) {
        Encomenda encomenda = encomendaCom(StatusEncomenda.PENDENTE);
        encomendaExiste(encomenda);

        controller.atualizarStatus(ID, novoStatus);

        assertThat(encomenda.getStatus()).isEqualTo(novoStatus);
        verify(encomendaRepositoy).save(encomenda);
    }

    @Test
    void respondeOkComOsDadosDaEncomendaJaAtualizada() {
        encomendaExiste(encomendaCom(StatusEncomenda.PENDENTE));

        ResponseEntity<EncomendaResponseDTO> resposta = controller.atualizarStatus(ID, StatusEncomenda.ENTREGUE);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
        EncomendaResponseDTO corpo = resposta.getBody();
        assertThat(corpo).isNotNull();
        assertThat(corpo.id()).isEqualTo(ID);
        assertThat(corpo.status()).isEqualTo(StatusEncomenda.ENTREGUE);
        assertThat(corpo.unidadeDestinoNome()).isEqualTo("101");
        assertThat(corpo.unidadeDestinoBloco()).isEqualTo("A");
        assertThat(corpo.descricaoAdicional()).isEqualTo("Caixa de eletrodoméstico");
        assertThat(corpo.porte()).isEqualTo(PorteEncomenda.GRANDE);
        assertThat(corpo.dataRecebimento()).isEqualTo(RELOGIO.instant());
    }

    @Test
    void alterarOStatusNaoMudaOsOutrosDadosDaEncomenda() {
        Encomenda encomenda = encomendaCom(StatusEncomenda.PENDENTE);
        UnidadeHabitacional unidade = encomenda.getUnidadeDestino();
        encomendaExiste(encomenda);

        controller.atualizarStatus(ID, StatusEncomenda.CANCELADA);

        assertThat(encomenda.getUnidadeDestino()).isSameAs(unidade);
        assertThat(encomenda.getDescricaoAdicional()).isEqualTo("Caixa de eletrodoméstico");
        assertThat(encomenda.getPorte()).isEqualTo(PorteEncomenda.GRANDE);
        assertThat(encomenda.getDataRecebimento()).isEqualTo(RELOGIO.instant());
    }

    @Test
    void encomendaInexistenteDaNaoEncontradoESemSalvar() {
        when(encomendaRepositoy.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.atualizarStatus(ID, StatusEncomenda.ENTREGUE))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Encomenda não encontrada");
        verify(encomendaRepositoy, never()).save(any());
    }

    /** ENTREGUE e CANCELADA são estados finais: nenhuma mudança é aceita depois deles. */
    @ParameterizedTest
    @CsvSource({
            "ENTREGUE,  CANCELADA",
            "ENTREGUE,  ENTREGUE",
            "ENTREGUE,  PENDENTE",
            "CANCELADA, ENTREGUE",
            "CANCELADA, CANCELADA",
            "CANCELADA, PENDENTE"
    })
    void encomendaForaDoStatusPendenteNaoPodeMaisSerAlteradaESemSalvar(StatusEncomenda atual, StatusEncomenda novo) {
        Encomenda encomenda = encomendaCom(atual);
        encomendaExiste(encomenda);

        assertThatThrownBy(() -> controller.atualizarStatus(ID, novo))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage(String.format("Não é permitida alteração de status de uma encomenda com status %s.", atual));
        assertThat(encomenda.getStatus()).isEqualTo(atual);
        verify(encomendaRepositoy, never()).save(any());
    }

    @Test
    void atualizarStatusNaoDependeDoUsuarioLogadoNemDeVinculosNemDeUnidades() {
        encomendaExiste(encomendaCom(StatusEncomenda.PENDENTE));

        controller.atualizarStatus(ID, StatusEncomenda.ENTREGUE);

        verifyNoInteractions(usuarioContext, identidadeIntegrationService, espacosIntegrationService);
    }

    // ---------- contrato da rota ----------

    @Test
    void soPorteiroEAdministradorPodemAtualizarOStatus() throws NoSuchMethodException {
        PreAuthorize regra = metodoAtualizarStatus().getAnnotation(PreAuthorize.class);

        assertThat(regra).as("método sem @PreAuthorize").isNotNull();
        assertThat(regra.value()).contains("PORTEIRO", "ADMINISTRADOR").doesNotContain("MORADOR", "SINDICO");
    }

    @Test
    void respondeAoPatchEEhTransacionalDeEscrita() throws NoSuchMethodException {
        Method metodo = metodoAtualizarStatus();

        assertThat(metodo.getAnnotation(PatchMapping.class)).as("método sem @PatchMapping").isNotNull();
        Transactional transacao = metodo.getAnnotation(Transactional.class);
        assertThat(transacao).as("método sem @Transactional").isNotNull();
        assertThat(transacao.readOnly()).isFalse();
    }

    @Test
    void aRotaDeclaraOPlaceholderDoIdLidoPeloPathVariable() throws NoSuchMethodException {
        Method metodo = metodoAtualizarStatus();

        assertThat(metodo.getParameters()[0].getAnnotation(PathVariable.class)).as("id sem @PathVariable").isNotNull();
        PatchMapping rota = AnnotatedElementUtils.findMergedAnnotation(metodo, PatchMapping.class);
        assertThat(rota).isNotNull();
        assertThat(Arrays.asList(rota.path()))
                .as("a rota do PATCH não declara {id}: o @PathVariable nunca será preenchido")
                .anyMatch(caminho -> caminho.contains("{id}"));
    }

    @Test
    void oNovoStatusVemDoCorpoDaRequisicao() throws NoSuchMethodException {
        assertThat(metodoAtualizarStatus().getParameters()[1].getAnnotation(RequestBody.class))
                .as("status sem @RequestBody").isNotNull();
    }

    // ---------- apoio ----------

    private static Method metodoAtualizarStatus() throws NoSuchMethodException {
        return ManterEncomendasController.class.getMethod("atualizarStatus", UUID.class, StatusEncomenda.class);
    }
}
