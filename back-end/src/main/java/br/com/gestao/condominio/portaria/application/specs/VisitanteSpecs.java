package br.com.gestao.condominio.portaria.application.specs;

import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;

import org.springframework.data.jpa.domain.Specification;

public class VisitanteSpecs {

  public static Specification<Visitante> comNome(String nome) {
    return (root, query, cb) -> {

      if (nome == null || nome.isBlank()) {
        return cb.conjunction();
      }
      return cb.like(cb.lower(root.get("nome")), "%" + nome.toLowerCase() + "%");
    };
  }

  public static Specification<Visitante> apenasAtivos() {
    return (root, query, cb) -> cb.equal(root.get("status"), StatusVisitante.ATIVO);
  }
}