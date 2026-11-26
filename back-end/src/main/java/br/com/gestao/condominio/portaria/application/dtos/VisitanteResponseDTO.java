package br.com.gestao.condominio.portaria.application.dtos;

import br.com.gestao.condominio.portaria.domain.entities.Visitante;

import java.util.UUID;

public record VisitanteResponseDTO(
    UUID id,
    String nome,
    String cpf
    ) {
  public static VisitanteResponseDTO de(Visitante visitante) {
    return new VisitanteResponseDTO(visitante.getId(), visitante.getNome(), visitante.getCpf());
  }
}
