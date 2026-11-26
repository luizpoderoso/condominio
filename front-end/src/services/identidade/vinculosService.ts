/** Serviço de Vínculos Habitacionais: cada função chama uma rota da API do módulo de Identidade (GerenciarVinculosAUnidadeController). */
import { apiRequest } from '@/services/api';

/** POST /vinculos — Porteiro, Síndico e Administrador. Só para usuários ativos com o papel de Morador. */
export function adicionarVinculo(idUsuario: string, idUnidade: string): Promise<void> {
    return apiRequest('/vinculos', {
        method: 'POST',
        body: { idUsuario, idUnidade },
        mensagens: { 404: 'Usuário não encontrado.', 409: 'O morador já está vinculado a essa unidade habitacional.' },
    });
}

/** DELETE /vinculos/{idVinculo} — Porteiro, Síndico e Administrador. */
export function removerVinculo(idVinculo: string): Promise<void> {
    return apiRequest(`/vinculos/${encodeURIComponent(idVinculo)}`, {
        method: 'DELETE',
        mensagens: { 404: 'Vínculo não encontrado.' },
    });
}
