package br.com.gestao.condominio.financas.application.services;

import br.com.gestao.condominio.core.interfaces.FinancasIntegrationService;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.springframework.stereotype.Service;

@Service
public class FinancasIntegrationServiceImpl implements FinancasIntegrationService {
    private final CobrancaRepository cobrancaRepository;

    public FinancasIntegrationServiceImpl(CobrancaRepository cobrancaRepository) {
        this.cobrancaRepository = cobrancaRepository;
    }

    @Override
    public boolean usuarioPossuiPendenciasFinanceiras(Usuario usuario) {
        return cobrancaRepository.contarCobrancasPendentesPorIdUsuario(usuario) > 0;
    }
}
