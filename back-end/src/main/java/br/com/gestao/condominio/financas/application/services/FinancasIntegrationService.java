package br.com.gestao.condominio.financas.application.services;

import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.springframework.stereotype.Service;

@Service
public class FinancasIntegrationService implements IFinancasIntegrationService {
    private final CobrancaRepository cobrancaRepository;

    public FinancasIntegrationService(CobrancaRepository cobrancaRepository) {
        this.cobrancaRepository = cobrancaRepository;
    }

    @Override
    public boolean usuarioPossuiPendenciasFinanceiras(Usuario usuario) {
        return cobrancaRepository.contarCobrancasPendentesPorIdUsuario(usuario) > 0;
    }
}
