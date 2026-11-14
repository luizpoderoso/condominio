package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.financas.application.dtos.DespesaFiltroDTO;
import br.com.gestao.condominio.financas.application.dtos.DespesaRequestDTO;
import br.com.gestao.condominio.financas.application.dtos.DespesaResponseDTO;
import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import br.com.gestao.condominio.financas.infrastructure.repositories.DespesaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ManterDespesasControllerTest {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final DespesaFiltroDTO SEM_FILTRO = new DespesaFiltroDTO(null, null);

    @Mock DespesaRepository despesaRepository;

    ManterDespesasController controller;
    UUID id;
    Despesa despesa;

    @BeforeEach
    void preparar() {
        controller = new ManterDespesasController(despesaRepository);
        id = UUID.randomUUID();
        despesa = Despesa.criar(new BigDecimal("1500.00"), "Conta de energia", NOVEMBRO);
        ReflectionTestUtils.setField(despesa, "id", id);
    }

    // ---- Listagem / consulta (RF37) ----

    @Test
    void listaComOrdenacaoFixaEIgnoraOSortDoCliente() {
        when(despesaRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(despesa)));

        Page<DespesaResponseDTO> pagina = controller.listar(SEM_FILTRO,
                PageRequest.of(2, 20, Sort.by(Sort.Direction.ASC, "valor")));

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(despesaRepository).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(20);
        assertThat(pageable.getValue().getSort()).isEqualTo(Sort.by(
                Sort.Order.desc("mesReferencia"), Sort.Order.asc("status"), Sort.Order.desc("id")));

        assertThat(pagina.getContent()).hasSize(1);
        DespesaResponseDTO dto = pagina.getContent().get(0);
        assertThat(dto.mesReferencia()).isEqualTo(NOVEMBRO);
        assertThat(dto.status()).isEqualTo(StatusDespesa.ATIVA);
        assertThat(dto.valor()).isEqualByComparingTo("1500.00");
    }

    @Test
    void consultaUmaDespesaPeloId() {
        when(despesaRepository.findById(id)).thenReturn(Optional.of(despesa));

        DespesaResponseDTO dto = controller.consultar(id);

        assertThat(dto.id()).isEqualTo(id);
        assertThat(dto.detalhes()).isEqualTo("Conta de energia");
    }

    @Test
    void consultaDeDespesaInexistenteDaNaoEncontrado() {
        when(despesaRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.consultar(id)).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    // ---- Registro (RF36) ----

    @Test
    void registraDespesaAtivaEResponde201() {
        ResponseEntity<DespesaResponseDTO> resposta = controller.criar(
                new DespesaRequestDTO("Limpeza da caixa d'água", new BigDecimal("800.00"), YearMonth.of(2026, 12)));

        ArgumentCaptor<Despesa> salva = ArgumentCaptor.forClass(Despesa.class);
        verify(despesaRepository).save(salva.capture());
        assertThat(salva.getValue().getStatus()).isEqualTo(StatusDespesa.ATIVA);
        assertThat(salva.getValue().getValor()).isEqualByComparingTo("800.00");
        assertThat(salva.getValue().getDetalhes()).isEqualTo("Limpeza da caixa d'água");
        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resposta.getBody().mesReferencia()).isEqualTo(YearMonth.of(2026, 12));
    }

    // ---- Atualização (RF38) ----

    @Test
    void atualizaOsDadosEPersiste() {
        when(despesaRepository.findById(id)).thenReturn(Optional.of(despesa));

        DespesaResponseDTO dto = controller.atualizar(id,
                new DespesaRequestDTO("Conta de energia reajustada", new BigDecimal("1800.00"), YearMonth.of(2026, 12)));

        verify(despesaRepository).save(despesa);
        assertThat(dto.valor()).isEqualByComparingTo("1800.00");
        assertThat(dto.detalhes()).isEqualTo("Conta de energia reajustada");
        assertThat(dto.mesReferencia()).isEqualTo(YearMonth.of(2026, 12));
    }

    @Test
    void atualizacaoDeDespesaInativaEhRecusadaESemPersistir() {
        despesa.inativarDespesa();
        when(despesaRepository.findById(id)).thenReturn(Optional.of(despesa));

        assertThatThrownBy(() -> controller.atualizar(id,
                new DespesaRequestDTO("Outro", new BigDecimal("1.00"), NOVEMBRO)))
                .isInstanceOf(RegraDeNegocioException.class);

        verify(despesaRepository, never()).save(any());
    }

    @Test
    void atualizacaoDeDespesaInexistenteDaNaoEncontrado() {
        when(despesaRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.atualizar(id,
                new DespesaRequestDTO("Outro", new BigDecimal("1.00"), NOVEMBRO)))
                .isInstanceOf(RecursoNaoEncontradoException.class);

        verify(despesaRepository, never()).save(any());
    }

    // ---- Inativação (RF39) ----

    @Test
    void inativaADespesaEPersiste() {
        when(despesaRepository.findById(id)).thenReturn(Optional.of(despesa));

        DespesaResponseDTO dto = controller.inativar(id);

        verify(despesaRepository).save(despesa);
        assertThat(dto.status()).isEqualTo(StatusDespesa.INATIVA);
    }

    @Test
    void inativarDeNovoDaConflitoESemPersistir() {
        despesa.inativarDespesa();
        when(despesaRepository.findById(id)).thenReturn(Optional.of(despesa));

        assertThatThrownBy(() -> controller.inativar(id)).isInstanceOf(ConflitoException.class);

        verify(despesaRepository, never()).save(any());
    }

    // ---- Permissões (RF12, RF36 a RF39, RD04) ----

    @Test
    void sindicoEAdministradorConsultamMasSoOAdministradorAltera() throws NoSuchMethodException {
        Method listar = ManterDespesasController.class.getMethod("listar", DespesaFiltroDTO.class, Pageable.class);
        Method consultar = ManterDespesasController.class.getMethod("consultar", UUID.class);
        Method criar = ManterDespesasController.class.getMethod("criar", DespesaRequestDTO.class);
        Method atualizar = ManterDespesasController.class.getMethod("atualizar", UUID.class, DespesaRequestDTO.class);
        Method inativar = ManterDespesasController.class.getMethod("inativar", UUID.class);

        for (Method leitura : List.of(listar, consultar)) {
            String regra = regraDe(leitura);
            assertThat(regra).contains("SINDICO", "ADMINISTRADOR").doesNotContain("MORADOR", "PORTEIRO");
        }
        for (Method escrita : List.of(criar, atualizar, inativar)) {
            String regra = regraDe(escrita);
            assertThat(regra).contains("ADMINISTRADOR").doesNotContain("SINDICO", "MORADOR", "PORTEIRO");
        }
    }

    private String regraDe(Method metodo) {
        PreAuthorize regra = metodo.getAnnotation(PreAuthorize.class);
        assertThat(regra).as("%s sem @PreAuthorize", metodo.getName()).isNotNull();
        return regra.value();
    }
}
