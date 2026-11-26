package br.com.gestao.condominio.financas.infrastructure.repositories;

import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.UUID;

@Repository
public interface DespesaRepository extends JpaRepository<Despesa, UUID>, JpaSpecificationExecutor<Despesa> {
    @Query ("SELECT COALESCE(SUM(despesa.valor), 0) FROM Despesa despesa WHERE despesa.status = :status AND YEAR(despesa.mesReferencia) = :ano AND MONTH(despesa.mesReferencia) = :mes")
    BigDecimal somarDespesasPorStatusEAnoEMes(
        @Param("status") StatusDespesa status,
        @Param("ano") int ano,
        @Param ("mes") int mes
    );
}
