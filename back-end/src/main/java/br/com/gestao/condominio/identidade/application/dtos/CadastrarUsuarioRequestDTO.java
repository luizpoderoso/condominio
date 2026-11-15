package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.br.CPF;

import java.time.LocalDate;

public record CadastrarUsuarioRequestDTO(
        @NotBlank(message = "O nome completo do usuário é obrigatório.")
        @Size(max = 120, message = "O nome completo do usuário deve possuir até 120 caracteres.")
        String nomeCompleto,

        @NotBlank(message = "O email do usuário é obrigatório.")
        @Email(message = "O email é inválido.")
        String email,

        @NotBlank(message = "O CPF do usuário é obrigatório.")
        @Size(min = 11, max = 11, message = "O CPF deve possuir exatamente 11 caracteres.")
        @CPF(message = "O CPF é inválido.")
        String cpf,

        @NotNull(message = "A data de nascimento do usuário é obrigatória.")
        @Past(message = "A data de nascimento do usuário deve estar no passado.")
        LocalDate dataNascimento,

        @NotBlank(message = "A senha do usuário é obrigatória.")
        @Size(min = 8, message = "A senha deve possuir no mínimo 8 caracteres") // Dicionário de Dados
        String senha
) {
}
