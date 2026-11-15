package br.com.gestao.condominio.identidade.application.dtos;

/** Resposta da redefinição de senha: a nova senha em texto puro */
public record SenhaRedefinidaDTO(
        String novaSenha
) {}
