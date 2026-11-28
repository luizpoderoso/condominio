/** Serviço de Visitantes: cada função chama uma rota da API do módulo de Portaria. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { FiltrosVisitantes, RegistrarVisitanteRequest, Visitante } from './tipos';

const APENAS_PORTARIA = 'Apenas o Porteiro e o Administrador podem gerenciar visitantes.';

/** GET /visitantes?nome=&page=&size= — devolve só os visitantes ativos. Porteiro e Administrador. */
export function listarVisitantes(filtros: FiltrosVisitantes = {}): Promise<Pagina<Visitante>> {
    return apiRequest(`/visitantes${montarConsulta(filtros)}`, {
        mensagens: { 403: APENAS_PORTARIA },
    });
}

/** POST /visitantes — Porteiro e Administrador. O CPF é único (conflito → 409). */
export function registrarVisitante(dados: RegistrarVisitanteRequest): Promise<Visitante> {
    return apiRequest('/visitantes', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Informe o nome (até 120 caracteres) e o CPF do visitante.',
            403: APENAS_PORTARIA,
            409: 'Já existe um visitante registrado com este CPF.',
        },
    });
}

/** POST /visitantes/{id}/inativacao — anonimiza nome e CPF; não há reativação. */
export function inativarVisitante(id: string): Promise<Visitante> {
    return apiRequest(`/visitantes/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: {
            403: APENAS_PORTARIA,
            404: 'Visitante não encontrado.',
            409: 'O visitante já está inativo.',
        },
    });
}
