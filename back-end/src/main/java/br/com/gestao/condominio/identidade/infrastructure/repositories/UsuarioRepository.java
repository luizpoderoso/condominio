package br.com.gestao.condominio.identidade.infrastructure.repositories;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import org.jspecify.annotations.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {
    @EntityGraph(attributePaths = {"papeis"})
    Optional<Usuario> findByEmail(String email);

    @EntityGraph(attributePaths = {"papeis", "vinculos"})
    @NonNull
    Optional<Usuario> findById(@NonNull UUID id);

    @EntityGraph(attributePaths = {"papeis"})
    Optional<Usuario> findByPapeisId(UUID idPapel);

    @EntityGraph(attributePaths = {"vinculos"})
    Optional<Usuario> findByVinculosId(UUID idVinculo);

    @EntityGraph(attributePaths = {"papeis"})
    Integer countByPapeisPapelAndStatus(Papel papel, StatusUsuario status);

    boolean existsByEmailAndIdNot(String email, UUID id);
    boolean existsByCpfAndIdNot(String cpf, UUID id);

    boolean existsByEmail(String email);

    boolean existsByCpf(String cpf);

    boolean existsByEmailOrCpf(String email, String cpf);

    Page<Usuario> findAll(Specification<Usuario> spec, Pageable pageable);
}
