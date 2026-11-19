package br.com.gestao.condominio.identidade.domain.mappers;

import br.com.gestao.condominio.identidade.domain.enums.Papel;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class PapelMapper {
    public static Papel de(String papel) {
        return switch (papel) {
            case "MORADOR" -> Papel.MORADOR;
            case "PORTEIRO" -> Papel.PORTEIRO;
            case "SINDICO" -> Papel.SINDICO;
            case "ADMINISTRADOR" -> Papel.ADMINISTRADOR;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Papel inválido.");
        };
    }
}