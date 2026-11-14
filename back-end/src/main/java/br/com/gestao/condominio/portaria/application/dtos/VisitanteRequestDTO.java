package br.com.gestao.condominio.portaria.application.dtos;

import org.hibernate.validator.constraints.br.CPF;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VisitanteRequestDTO(
        @NotBlank(message = "O nome do visitante é obrigatorio") @Size(max = 120, message = "O nome deve ter no maximo 120 caracteres") String nome,

        @NotBlank(message = "O CPF é obrigatorio") @CPF(message = "CPF invalido") String cpf

) {
}
