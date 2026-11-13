package br.com.gestao.condominio.financas.infrastructure;

import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ICobrancaRepository extends JpaRepository<Cobranca, UUID> {
    @Query("SELECT DISTINCT COUNT(c.id) FROM Cobranca c " +
            "JOIN UnidadeHabitacional u ON c.unidade = u " +
            "JOIN VinculoHabitacional v ON u = v.unidade " +
            "WHERE c.status != 'PAGA' " +
            "AND v.usuario = :usuario")
    Integer contarCobrancasPendentesPorIdUsuario(@Param("usuario") Usuario usuario);
}
