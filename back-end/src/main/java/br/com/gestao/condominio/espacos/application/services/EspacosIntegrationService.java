package br.com.gestao.condominio.espacos.application.services;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.infrastructure.repository.UnidadeHabitacionalRepository;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor 
public class EspacosIntegrationService implements IEspacosIntegrationService {

    private final UnidadeHabitacionalRepository unidadeRepository;

    @Override 
    @Transactional(readOnly = true)
    public int contarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario){
        return (int) unidadeRepository.countAtivasEOcupadas(statusAtividade, statusUsuario);
    }

    @Override 
    @Transactional(readOnly = true)
    public List<UnidadeHabitacional> buscarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario){
        // Repasse os parâmetros recebidos pelo método para o repositório
        return unidadeRepository.findAtivasEOcupadas(statusAtividade, statusUsuario);
    }

    @Override 
    @Transactional(readOnly = true)
    public boolean isUnidadeDoMorador(UUID idUnidade, UUID idRequisitante) {
        return unidadeRepository.existsByIdAndVinculos_Usuario_Id(idUnidade, idRequisitante);
    }
      
    @Override
    @Transactional
    public void marcarUnidadeComoAdimplente(UUID idUnidade) {
        buscarUnidadePorId(idUnidade).marcarComoAdimplente();
    }

    @Transactional(readOnly = true)
    @Override
    public UnidadeHabitacional buscarUnidadePorId(UUID idUnidade) {
        return unidadeRepository.findById(idUnidade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade Habitacional não encontrada"));
    }

    @Override
    @Transactional
    public void registrarInadimplencia(List<UUID> idsUnidades) {
        unidadeRepository.findAllById(idsUnidades)
                .forEach(UnidadeHabitacional::registrarInadimplencia);
    }

}
