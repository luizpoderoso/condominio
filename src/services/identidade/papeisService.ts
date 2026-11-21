/** Serviço de Papéis: cada função chama uma rota da API do módulo de Identidade (GerenciarPapelDoUsuarioController). */
import { apiRequest } from '@/services/api';
import type { Perfil } from './tipos';

/**
 * Papéis que cada perfil pode adicionar ou remover (assegurarAutorizacao no back-end):
 * Porteiro não gerencia papéis pela interface; Síndico gerencia Morador e Porteiro; Administrador gerencia todos.
 */
export const PAPEIS_GERENCIAVEIS: Record<Perfil, Perfil[]> = {
    MORADOR: [],
    PORTEIRO: [], // Porteiro não pode remover papéis, apenas criar.
    SINDICO: ['MORADOR', 'PORTEIRO'],
    ADMINISTRADOR: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
};

/** POST /papeis — Porteiro, Síndico e Administrador. 409 se o usuário já possuir o papel. */
export function adicionarPapel(idUsuario: string, papel: Perfil): Promise<void> {
    return apiRequest('/papeis', {
        method: 'POST',
        body: { idUsuario, papel },
        mensagens: { 404: 'Usuário não encontrado.', 409: 'O usuário já possui esse papel.' },
    });
}

/** DELETE /papeis/{idPapel} — não remove o papel de Administrador do único Administrador ativo. */
export function removerPapel(idPapel: string): Promise<void> {
    return apiRequest(`/papeis/${encodeURIComponent(idPapel)}`, {
        method: 'DELETE',
        mensagens: { 404: 'Papel não encontrado.' },
    });
}
