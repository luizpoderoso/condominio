package br.com.gestao.condominio.identidade.infrastructure.repositories;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    @EntityGraph(attributePaths = {"papeis"})
    Optional<Usuario> findByEmail(String email);

    @EntityGraph(attributePaths = {"papeis"})
    Integer countByPapeisPapelAndStatus(Papel papel, StatusUsuario status);

    boolean existsByEmailAndIdNot(String email, UUID id);
    boolean existsByCpfAndIdNot(String cpf, UUID id);
}
