package br.com.gestao.condominio.core.exceptions;

/** Regra de negócio violada (vira HTTP 422). */
public class RegraDeNegocioException extends RuntimeException {
    public RegraDeNegocioException(String mensagem) {
        super(mensagem);
    }
}
