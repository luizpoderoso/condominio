package br.com.gestao.condominio.espacos.application.services;

import java.util.List;
import java.util.UUID;

import lombok.RequiredArgsConstructor;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;


@Service 
@RequiredArgsConstructor 
public class EspacosIntegrationService implements IEspacosIntegrationService {
    private final UnidadeHabitacionalRepository unidadeRepo;

    @Override 
    @Transactional(readOnly = true)
    public int contarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario){
        return (int) unidadeRepo.countAtivasEOcupadas(statusAtividade, statusUsuario);
    }

    @Override 
    @Transactional(readOnly = true)
    public List<UnidadeHabitacional> buscarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario){
        // Repasse os parâmetros recebidos pelo método para o repositório
        return unidadeRepo.findAtivasEOcupadas(statusAtividade, statusUsuario);
    }

    @Override 
    @Transactional(readOnly = true)
    public boolean isUnidadeDoMorador(UUID idUnidade, UUID idRequisitante)
    {
        return unidadeRepo.existsByIdAndVinculos_Usuario_Id(idUnidade, idRequisitante);
      
    @Transactional(readOnly = true)
    @Override
    public UnidadeHabitacional buscarUnidadePorId(UUID idUnidade) {
        return unidadeRepository.findById(idUnidade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade Habitacional não encontrada"));
    }
}
