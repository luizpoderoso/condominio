package br.com.gestao.condominio.comunicacao.domain.enums;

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
}
