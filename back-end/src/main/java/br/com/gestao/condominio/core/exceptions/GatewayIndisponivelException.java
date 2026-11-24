package br.com.gestao.condominio.core.exceptions;

/** gateway de pagamentos fora do ar ou respondendo com erro (vira HTTP 503) */
public class GatewayIndisponivelException extends RuntimeException {
    public GatewayIndisponivelException(String mensagem) {
        super(mensagem);
    }

    public GatewayIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
