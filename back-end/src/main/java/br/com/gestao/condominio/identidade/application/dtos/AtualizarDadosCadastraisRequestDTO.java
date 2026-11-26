package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

import java.time.LocalDate;

public record AtualizarDadosCadastraisRequestDTO(

        @Size(max = 120, message = "Limite de caracteres atingido.")
        String nomeCompleto,
        @CPF(message = "Cpf incorreto.")
        String cpf,
        @Past(message = "Data de nascimento inválida.")
        LocalDate dataNascimento,
        // Ausente (null) mantém o e-mail atual; informado, não pode ser vazio (o @Email aceita texto vazio)
        @Email(message = "Formato de email inválido.")
        @Pattern(regexp = ".*\\S.*", message = "E-mail inválido.")
        String email,
        @Size(min = 8, message = "A senha deve ter no mínimo 8 caracteres.")
        String novaSenha,
        @NotBlank(message = "É necessário confirmar a Senha atual para realizar as mudanças. ")
        String senhaAtual
) {

}
