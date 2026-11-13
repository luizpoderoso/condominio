package br.com.gestao.condominio.comunicacao.domain.enums;

import java.util.EnumSet;
import java.util.Set;

public enum StatusChamado {
    ABERTO(1),
    EM_ANDAMENTO(2),
    FINALIZADO(3),
    CANCELADO(4);

    private final int prioridade;

    StatusChamado(int prioridade) {
        this.prioridade = prioridade;
    }

    public int prioridade() {
        return prioridade;
    }

    public Set<StatusChamado> transicoesPermitidas() {
        return switch (this) {
            case ABERTO -> EnumSet.of(EM_ANDAMENTO, CANCELADO);
            case EM_ANDAMENTO -> EnumSet.of(FINALIZADO, CANCELADO);
            case FINALIZADO, CANCELADO -> EnumSet.noneOf(StatusChamado.class);
        };
    }

    public boolean podeIrPara(StatusChamado destino) {
        return transicoesPermitidas().contains(destino);
    }
}
