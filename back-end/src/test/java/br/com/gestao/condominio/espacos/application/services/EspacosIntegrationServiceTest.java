package br.com.gestao.condominio.espacos.application.services;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.espacos.infrastructure.repositories.UnidadeHabitacionalRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Serviço de integração do módulo de Espaços com os demais módulos. */
class EspacosIntegrationServiceTest {

    @Test
    void registrarInadimplenciaMarcaTodasAsUnidadesInformadas() {
        UnidadeHabitacionalRepository repository = mock(UnidadeHabitacionalRepository.class);
        EspacosIntegrationServiceImpl service = new EspacosIntegrationServiceImpl(repository);

        UnidadeHabitacional unidade1 = UnidadeHabitacional.cadastrar("101", "A");
        UnidadeHabitacional unidade2 = UnidadeHabitacional.cadastrar("102", "A");
        List<UUID> ids = List.of(UUID.randomUUID(), UUID.randomUUID());
        when(repository.findAllById(ids)).thenReturn(List.of(unidade1, unidade2));

        service.registrarInadimplencia(ids);

        assertThat(unidade1.getStatusInadimplencia()).isEqualTo(StatusInadimplencia.INADIMPLENTE);
        assertThat(unidade2.getStatusInadimplencia()).isEqualTo(StatusInadimplencia.INADIMPLENTE);
    }
}
