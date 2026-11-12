package br.com.gestao.condominio.identidade.application.dtos;

import java.util.List;

public record SessaoAutorizadaDTO(String token, String refreshToken, List<String> papeis) {
}
