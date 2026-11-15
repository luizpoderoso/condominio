package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.br.CPF;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public record AtualizarUsuarioRequestDTO(

        Optional<@Size(max = 120, message = "O nome completo do usuário deve possuir até 120 caracteres.") String> nomeCompleto,

        Optional<@Email(message = "O email é inválido.") String> email,

        Optional<@Size(min = 11, max = 11, message = "O CPF deve possuir exatamente 11 caracteres.")
                @CPF(message = "O CPF é inválido.")String> cpf,

        Optional<@Past(message = "A data de nascimento do usuário deve estar no passado.")LocalDate> dataNascimento
) {
}
