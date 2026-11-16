/**
 * Atualizar Dados Cadastrais — o próprio usuário altera seus dados e credenciais.
 */
import { apiRequest } from '@/services/api';
import type { AtualizarDadosCadastraisRequest, UsuarioResponse } from './tipos';

/**
 * PATCH /api/perfil-usuario/meu-perfil — exige a senha atual; campos ausentes não são alterados.
 * Senha atual errada, CPF/e-mail já usados e menor de 18 anos voltam como 422 com `detail`.
 */
export function atualizarMeuPerfil(dados: AtualizarDadosCadastraisRequest): Promise<UsuarioResponse> {
    return apiRequest('/perfil-usuario/meu-perfil', {
        method: 'PATCH',
        body: dados,
        mensagens: {
            422: 'Não foi possível atualizar os dados. Verifique as informações.',
        },
    });
}
