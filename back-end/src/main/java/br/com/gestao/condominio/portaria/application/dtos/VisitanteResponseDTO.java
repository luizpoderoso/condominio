package br.com.gestao.condominio.portaria.application.dtos;

import java.util.UUID;

import br.com.gestao.condominio.portaria.domain.entities.Visitante;

public record VisitanteResponseDTO(
    UUID id,
    String nome,
    String cpf) {
  public static VisitanteResponseDTO de(Visitante v) {
    return new VisitanteResponseDTO(v.getId(), v.getNome(), v.getCpf());
  }
}
