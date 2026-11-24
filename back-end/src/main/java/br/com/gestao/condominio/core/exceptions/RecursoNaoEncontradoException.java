package br.com.gestao.condominio.core.exceptions;

/** Recurso inexistente ou que não pertence ao usuário (vira HTTP 404). */
public class RecursoNaoEncontradoException extends RuntimeException{
    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
