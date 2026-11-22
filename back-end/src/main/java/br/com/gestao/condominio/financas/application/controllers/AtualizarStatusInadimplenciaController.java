package br.com.gestao.condominio.financas.application.controllers;

import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import br.com.gestao.condominio.financas.infrastructure.repositories.CobrancaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

// Rotina diária para mudar o status para inadimplente de unidades habitacionais sem cobranças pagas pós data de vencimento.
@Component
@RequiredArgsConstructor
public class AtualizarStatusInadimplenciaController {

    private final CobrancaRepository cobrancaRepository;
    private final IEspacosIntegrationService espacosIntegrationService;
    private final Clock clock;

    //Todo dia 3 da manhã
    @Scheduled(cron = "0 0 3 * * *", zone = "${app.zona-horaria}")
    public void executarRotina() {
        LocalDate hoje = LocalDate.now(clock);

        List<UUID> idsUnidades = cobrancaRepository
                .findByStatusAndDataVencimentoBeforeAndUnidade_StatusInadimplencia(
                        StatusCobranca.PENDENTE, hoje, StatusInadimplencia.ADIMPLENTE)
                .stream()
                .map(cobranca -> cobranca.getUnidade().getId())
                .distinct()
                .toList();

        if (idsUnidades.isEmpty()) {
            System.out.println("Rotina de inadimplência: nenhuma unidade para atualizar.");
            return;
        }

        espacosIntegrationService.registrarInadimplencia(idsUnidades);
        System.out.println("Rotina de inadimplência: " + idsUnidades.size() + " unidade(s) marcada(s) como inadimplente(s).");
    }
}
