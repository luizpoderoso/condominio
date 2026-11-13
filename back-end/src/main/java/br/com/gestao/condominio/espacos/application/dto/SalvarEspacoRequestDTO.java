package br.com.gestao.condominio.espacos.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Dados de um espaço de lazer, no cadastro e na edição. */
public record SalvarEspacoRequestDTO(
        @NotBlank(message = "O nome do espaço é obrigatório")
        @Size(max = 50, message = "O nome do espaço deve ter no máximo 50 caracteres")
        String nome,

        @NotNull(message = "A capacidade máxima é obrigatória")
        @Positive(message = "A capacidade máxima deve ser maior que zero")
        Integer capacidadeMaxima,

        @NotEmpty(message = "O espaço de lazer deve ter ao menos um turno")
        List<@Valid @NotNull TurnoRequestDTO> turnos
) {}
