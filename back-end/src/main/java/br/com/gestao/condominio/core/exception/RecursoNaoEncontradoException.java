package br.com.gestao.condominio.core.exception;

/** Recurso inexistente ou que não pertence ao usuário (vira HTTP 404). */
public class RecursoNaoEncontradoException extends RuntimeException{
    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
