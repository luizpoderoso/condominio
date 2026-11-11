package br.com.gestao.condominio.core.exception;

/** Conflito de estado ou duplicidade de recurso (vira HTTP 409). */
public class ConflitoException extends RuntimeException{
    public ConflitoException(String message) {
        super(message);
    }
}
