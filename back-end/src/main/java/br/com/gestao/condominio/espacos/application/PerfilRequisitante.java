package br.com.gestao.condominio.espacos.application;

/**
 * PROVISÓRIO: perfil com que o usuário está operando, recebido no header {@code X-Perfil}.
 * Simula o perfil escolhido no login (UC01) enquanto não existe autenticação por JWT;
 * quando existir, o perfil virá do token e este enum/header deve ser removido.
 */
public enum PerfilRequisitante {
    MORADOR, PORTEIRO, SINDICO, ADMINISTRADOR;

    /** Morador só enxerga e altera reservas das próprias unidades (Tabela 19 / RBAC). */
    public boolean restritoAsProprias() {
        return this == MORADOR;
    }
}
