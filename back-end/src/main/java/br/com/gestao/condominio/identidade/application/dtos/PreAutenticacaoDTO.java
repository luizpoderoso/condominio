package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.enums.Papel;

import java.util.List;

public record PreAutenticacaoDTO(String preAuthToken, List<Papel> papeis) {
}
