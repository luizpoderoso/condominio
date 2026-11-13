package br.com.gestao.condominio.financas.application.controller;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.security.UsuarioAutenticado;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.application.services.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.financas.application.dto.CobrancaResponseDTO;
import br.com.gestao.condominio.financas.application.dto.RegistrarCobrancaRequestDTO;
import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.infrastructure.repository.CobrancaRepository;
import br.com.gestao.condominio.financas.infrastructure.repository.DespesaRepository;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManterCobrancasControllerTest {

    @Mock
    private CobrancaRepository cobrancaRepo;

    @Mock
    private DespesaRepository despesaRepo;

    @Mock
    private IEspacosIntegrationService espacoIntegrationService;

    @Mock
    private UsuarioContext usuarioContext;

    @Mock
    private Clock clock;

    @InjectMocks
    private ManterCobrancasController controller;

    @Test
    @DisplayName("Deve registrar cobranças com sucesso quando usuário for ADMINISTRADOR")
    void deveRegistrarCobrancasQuandoAdministrador() {
        // Arrange
        UUID adminId = UUID.randomUUID();
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(adminId, Papel.ADMINISTRADOR));

        UnidadeHabitacional unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());
        unidade.setNome("101");

        when(espacoIntegrationService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO))
                .thenReturn(List.of(unidade));
        when(cobrancaRepo.existsByUnidadeIdAndMesReferencia(any(), any()))
                .thenReturn(false);
        when(cobrancaRepo.saveAll(anyList()))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var dto = new RegistrarCobrancaRequestDTO(
                LocalDate.of(2026, 11, 15), // Será normalizado para dia 01
                LocalDate.of(2026, 11, 25),
                new BigDecimal("350.00")
        );

        // Act
        List<CobrancaResponseDTO> resultado = controller.registrarCobrancas(dto);

        // Assert
        assertEquals(1, resultado.size());
        verify(cobrancaRepo, times(1)).saveAll(anyList());
    }

    @Test
    @DisplayName("Deve lançar exceção ao tentar gerar cobrança duplicada no mesmo mês")
    void deveBloquearCobrancaDuplicada() {
        // Arrange
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.ADMINISTRADOR));

        UnidadeHabitacional unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());
        unidade.setNome("102");

        when(espacoIntegrationService.buscarUnidadesAtivasEOcupadas(StatusAtividade.ATIVO, StatusUsuario.ATIVO))
                .thenReturn(List.of(unidade));
        when(cobrancaRepo.existsByUnidadeIdAndMesReferencia(unidade.getId(), LocalDate.of(2026, 11, 1)))
                .thenReturn(true);

        var dto = new RegistrarCobrancaRequestDTO(
                LocalDate.of(2026, 11, 10),
                LocalDate.of(2026, 11, 20),
                new BigDecimal("350.00")
        );

        // Act & Assert
        assertThrows(RegraDeNegocioException.class, () -> controller.registrarCobrancas(dto));
        verify(cobrancaRepo, never()).saveAll(anyList());
    }

    @Test
    @DisplayName("Deve retornar 403 Forbidden quando PORTEIRO tentar listar cobranças")
    void deveNegarAcessoAoPorteiroNaListagem() {
        // Arrange
        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(UUID.randomUUID(), Papel.PORTEIRO));

        // Act & Assert
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.listarCobrancas(null, null, null, null, null));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    @DisplayName("Deve bloquear MORADOR tentando consultar cobranças de unidade de terceiros")
    void deveBloquearMoradorConsultandoOutraUnidade() {
        // Arrange
        UUID idMorador = UUID.randomUUID();
        UUID idUnidadeAlheia = UUID.randomUUID();

        when(usuarioContext.obterUsuarioLogado())
                .thenReturn(new UsuarioAutenticado(idMorador, Papel.MORADOR));
        when(espacoIntegrationService.isUnidadeDoMorador(idUnidadeAlheia, idMorador))
                .thenReturn(false);

        // Act & Assert
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.listarCobrancas(null, null, null, idUnidadeAlheia, null));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}