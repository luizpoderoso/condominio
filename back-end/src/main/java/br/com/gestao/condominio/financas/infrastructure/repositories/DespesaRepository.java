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
    @Query ("SELECT COALESCE(SUM(d.valor), 0) FROM Despesa d WHERE d.status = :status AND YEAR(d.mesReferencia) = :ano AND MONTH(d.mesReferencia) = :mes")
    BigDecimal somarDespesasPorStatusEAnoEMes(
        @Param("status") StatusDespesa status,
        @Param("ano") int ano,
        @Param ("mes") int mes
    );
}
