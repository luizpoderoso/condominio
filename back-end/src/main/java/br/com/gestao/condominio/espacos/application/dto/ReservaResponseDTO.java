package br.com.gestao.condominio.espacos.application.dto;

import java.time.LocalDate;
import java.util.UUID;

public record ReservaResponseDTO(
        UUID idReserva,
        String espacoNome,
        LocalDate dataReserva,
        String status
) {}