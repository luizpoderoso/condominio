package br.com.gestao.condominio.identidade.application.services;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Gera as senhas aleatórias da redefinição de senha */
@Component
public class GeradorDeSenha {
    static final int TAMANHO = 12;

    // Sem caracteres ambíguos (0/O, 1/I/l)
    static final String LETRAS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    static final String DIGITOS = "23456789";
    private static final String ALFABETO = LETRAS + DIGITOS;

    private final SecureRandom random = new SecureRandom();

    /** Senha de {@value #TAMANHO} caracteres, com pelo menos uma letra e um dígito. */
    public String gerar() {
        char[] senha = new char[TAMANHO];
        senha[0] = sortear(LETRAS);
        senha[1] = sortear(DIGITOS);
        for (int i = 2; i < TAMANHO; i++)
            senha[i] = sortear(ALFABETO);

        embaralhar(senha);
        return new String(senha);
    }

    private char sortear(String caracteres) {
        return caracteres.charAt(random.nextInt(caracteres.length()));
    }

    private void embaralhar(char[] caracteres) {
        for (int i = caracteres.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char troca = caracteres[i];
            caracteres[i] = caracteres[j];
            caracteres[j] = troca;
        }
    }
}
