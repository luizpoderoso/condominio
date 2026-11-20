package br.com.gestao.condominio.portaria.application.specs;

import br.com.gestao.condominio.portaria.domain.entities.Visitante;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;

import org.springframework.data.jpa.domain.Specification;

public class VisitanteSpecs {

  public static Specification<Visitante> comNome(String nome) {
    return (root, query, criteriaBuilder) -> {

      if (nome == null || nome.isBlank()) {
        return criteriaBuilder.conjunction();
      }
      return criteriaBuilder.like(criteriaBuilder.lower(root.get("nome")), "%" + nome.toLowerCase() + "%");
    };
  }

  public static Specification<Visitante> apenasAtivos() {
    return (root, query, criteriaBuilder) -> criteriaBuilder.equal(root.get("status"), StatusVisitante.ATIVO);
  }
}