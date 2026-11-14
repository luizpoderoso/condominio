package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

import java.time.LocalDate;

public record AtualizarDadosRequestDTO(

        @Size(max = 120, message = "Limite de caracteres atingido.")
        String nomeCompleto,
        @CPF(message = "Cpf incorreto.")
        String cpf,
        @Past(message = "Data de nascimento inválida.")
        LocalDate dataNascimento,
        @Email(message = "Formato de email inválido.")
        String email,
        @Size(min = 6, message = "A senha deve ter no míno 6 caracteres.")
        String senha,
        @NotBlank(message = "É necessário confirmar a senha atual para realizar as mudanças. ")
        String senhaAtual
) {

}
