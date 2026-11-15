/** Serviço de Encomendas: cada função chama uma rota da API do módulo de Portaria. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Encomenda, FiltrosEncomendas, RegistrarEncomendaRequest, StatusEncomenda } from './encomendasTipos';

const APENAS_PORTARIA = 'Apenas o Porteiro e o Administrador podem gerenciar encomendas.';

/**
 * GET /encomendas?de=&ate=&status=&page=&size=
 * Morador recebe só as encomendas das suas unidades; Porteiro, Síndico e Administrador recebem todas.
 * A ordem (mais recentes primeiro) vem da API.
 */
export function listarEncomendas(filtros: FiltrosEncomendas = {}): Promise<Pagina<Encomenda>> {
    return apiRequest(`/encomendas${montarConsulta(filtros)}`, {
        mensagens: { 400: 'Filtro inválido. Confira o período e o status informados.' },
    });
}

/** POST /encomendas — Porteiro e Administrador. A encomenda nasce PENDENTE, com a data/hora atual. */
export function registrarEncomenda(dados: RegistrarEncomendaRequest): Promise<Encomenda> {
    return apiRequest('/encomendas', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Escolha a unidade de destino (a descrição aceita até 255 caracteres).',
            403: APENAS_PORTARIA,
            404: 'Unidade habitacional não encontrada.',
        },
    });
}

/**
 * PATCH /encomendas/{id}/atualizar-status — Porteiro e Administrador.
 * O corpo é o próprio status, como string JSON (`"ENTREGUE"`), e só uma encomenda PENDENTE pode mudar:
 * ENTREGUE e CANCELADA são estados finais (422).
 */
export function atualizarStatusEncomenda(id: string, status: StatusEncomenda): Promise<Encomenda> {
    return apiRequest(`/encomendas/${encodeURIComponent(id)}/atualizar-status`, {
        method: 'PATCH',
        body: status,
        mensagens: {
            403: APENAS_PORTARIA,
            404: 'Encomenda não encontrada.',
            422: 'Só uma encomenda pendente pode ter o status alterado.',
        },
    });
}
