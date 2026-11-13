package br.com.gestao.condominio.espacos.application.services;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EspacosIntegrationService implements IEspacosIntegrationService {

    private final UnidadeHabitacionalRepository unidadeRepository;

    @Transactional(readOnly = true)
    @Override
    public UnidadeHabitacional buscarUnidadePorId(UUID idUnidade) {
        return unidadeRepository.findById(idUnidade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade Habitacional não encontrada"));
    }
}
