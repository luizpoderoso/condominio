package br.com.gestao.condominio.portaria.application.dtos;

import br.com.gestao.condominio.portaria.domain.entities.Visita;
import br.com.gestao.condominio.portaria.domain.entities.Visitante;

import java.util.List;
import java.util.UUID;

public record VisitanteResponseDTO(
    UUID id,
    String nome,
    String cpf,
    List<Visita> visitas
    ) {
  public static VisitanteResponseDTO de(Visitante v) {  //Lembrar de mudar para retornar as visitas
    return new VisitanteResponseDTO(v.getId(), v.getNome(), v.getCpf(), v.getVisitas());
  }
}
