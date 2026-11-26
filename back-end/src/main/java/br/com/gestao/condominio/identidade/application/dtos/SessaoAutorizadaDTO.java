package br.com.gestao.condominio.identidade.application.dtos;

public record SessaoAutorizadaDTO(String token, String refreshToken, String papel) {
}
