package br.com.gestao.condominio.identidade.infrastructure.specifications;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

// Filtros da listagem de usuários
public final class UsuarioSpecifications {
    private UsuarioSpecifications() {
    }

    // Nome completo, sem diferenciar maiúsculas de minúsculas
    public static Specification<Usuario> nomeCompletoContem(String termo) {
        String padrao = "%" + termo.trim().toLowerCase(Locale.ROOT) + "%";

        return (usuario, query, criteriaBuilder) ->
                criteriaBuilder.like(criteriaBuilder.lower(usuario.get("nomeCompleto")), padrao);
    }

    // todo: decidir se fica pois não está previsto nos requisitos
    public static Specification<Usuario> comStatus(StatusUsuario status) {
        return (usuario, query, criteriaBuilder) ->
                criteriaBuilder.equal(usuario.get("status"), status);
    }

    // Usuários que possuem o papel informado.
    public static Specification<Usuario> comPapel(Papel papel) {
        return (usuario, query, criteriaBuilder) ->
                criteriaBuilder.equal(usuario.join("papeis").get("papel"), papel);
    }
}