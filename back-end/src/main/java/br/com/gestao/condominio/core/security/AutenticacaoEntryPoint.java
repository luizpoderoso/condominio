package br.com.gestao.condominio.core.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Resposta 401 de uma rota protegida acessada sem autenticação válida.
 * Devolve um ProblemDetail (mesmo formato do GlobalExceptionHandler) com o motivo,
 * que o SecurityFilter registra na requisição ao rejeitar o token.
 */
public class AutenticacaoEntryPoint implements AuthenticationEntryPoint {

    /** Atributo da requisição com o motivo da rejeição do token. */
    public static final String ATRIBUTO_ERRO_TOKEN = "condominio.jwt.erro";
    public static final String TOKEN_EXPIRADO = "expirado";
    public static final String TOKEN_INVALIDO = "invalido";

    static final String MENSAGEM_EXPIRADO = "Sua sessão expirou. Entre novamente.";
    static final String MENSAGEM_INVALIDO = "Token de acesso inválido.";
    static final String MENSAGEM_SEM_TOKEN = "Autenticação necessária.";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        Object erro = request.getAttribute(ATRIBUTO_ERRO_TOKEN);

        String detalhe;
        if (TOKEN_EXPIRADO.equals(erro)) {
            detalhe = MENSAGEM_EXPIRADO;
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                    "Bearer error=\"invalid_token\", error_description=\"The access token expired\"");
        } else if (TOKEN_INVALIDO.equals(erro)) {
            detalhe = MENSAGEM_INVALIDO;
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
        } else {
            detalhe = MENSAGEM_SEM_TOKEN;
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("""
                {"type":"about:blank","title":"Unauthorized","status":401,"detail":"%s","instance":"%s"}"""
                .formatted(detalhe, json(request.getRequestURI())));
    }

    /** Escapa aspas e barras invertidas para o valor caber numa string JSON. */
    private static String json(String valor) {
        return valor == null ? "" : valor.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
