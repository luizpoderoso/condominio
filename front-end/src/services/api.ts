import { lerSessao, MENSAGEM_SESSAO_EXPIRADA, notificarSessaoExpirada, tokenExpirado } from '@/auth/sessaoArmazenada';

/** Base da API, já com o /api do context-path. Padrão: proxy do Vite em desenvolvimento. */
const API_URL = (import.meta.env.VITE_API_URL || '/api').replace(/\/$/, '');

/** Erro de uma chamada à API. `status` 0 indica falha de rede (servidor inacessível). */
export class ErroServico extends Error {
    constructor(
        readonly status: number,
        mensagem: string,
    ) {
        super(mensagem);
        this.name = 'ErroServico';
    }
}

/** Mensagens específicas por código HTTP, usadas quando a API não envia o campo `detail`. */
export type MensagensPorStatus = Partial<Record<number, string>>;

interface OpcoesRequisicao {
    method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
    body?: unknown;
    mensagens?: MensagensPorStatus;
}

const MENSAGENS_PADRAO: MensagensPorStatus = {
    0: 'Não foi possível conectar ao servidor. Tente novamente mais tarde.',
    400: 'Os dados enviados são inválidos.',
    401: MENSAGEM_SESSAO_EXPIRADA,
    403: 'Você não tem permissão para executar esta ação.',
    404: 'Recurso não encontrado.',
    409: 'A operação conflita com um registro existente.',
    500: 'Erro interno no servidor. Tente novamente mais tarde.',
};

/**
 * Faz uma requisição à API e devolve o corpo já convertido de JSON.
 *
 * Em toda requisição com sessão ativa, envia:
 * - `Authorization: Bearer <token>` — o token recebido no login;
 *
 * Se o token já expirou, a requisição nem é enviada: a sessão é encerrada e o usuário volta ao login.
 * O mesmo acontece se a API responder 401 numa requisição autenticada (ex.: sessão revogada no servidor).
 */
export async function apiRequest<T>(caminho: string, opcoes: OpcoesRequisicao = {}): Promise<T> {
    const { method = 'GET', body, mensagens = {} } = opcoes;
    const sessao = lerSessao();

    const headers: Record<string, string> = { Accept: 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (sessao) {
        if (tokenExpirado(sessao.token)) {
            notificarSessaoExpirada();
            throw new ErroServico(401, MENSAGEM_SESSAO_EXPIRADA);
        }
        headers.Authorization = `Bearer ${sessao.token}`;
    }

    let resposta: Response;
    try {
        resposta = await fetch(`${API_URL}${caminho}`, {
            method,
            headers,
            body: body !== undefined ? JSON.stringify(body) : undefined,
        });
    } catch {
        throw new ErroServico(0, MENSAGENS_PADRAO[0]!);
    }

    if (!resposta.ok) {
        if (resposta.status === 401 && sessao) notificarSessaoExpirada();
        const detail = await lerDetalhe(resposta);
        const mensagem = detail ?? mensagens[resposta.status] ?? MENSAGENS_PADRAO[resposta.status];
        throw new ErroServico(resposta.status, mensagem ?? `Erro inesperado (HTTP ${resposta.status}).`);
    }

    // 204 No Content (ex.: logout) e endpoints `void` do Spring (200 sem corpo) não têm JSON
    if (resposta.status === 204) return undefined as T;
    const texto = await resposta.text();
    return (texto ? JSON.parse(texto) : undefined) as T;
}

/** Lê o campo `detail` do ProblemDetail devolvido pelo GlobalExceptionHandler, se houver. */
async function lerDetalhe(resposta: Response): Promise<string | undefined> {
    try {
        const corpo: unknown = await resposta.json();
        if (corpo && typeof corpo === 'object' && 'detail' in corpo && typeof corpo.detail === 'string') {
            return corpo.detail;
        }
    } catch {
        // corpo vazio ou não-JSON
    }
    return undefined;
}

/** Texto amigável para qualquer erro capturado numa tela. */
export function mensagemDeErro(erro: unknown): string {
    return erro instanceof ErroServico ? erro.message : 'Algo deu errado. Tente novamente.';
}

/**
 * Monta os parâmetros da URL (`?a=1&b=2`) de uma consulta, ignorando valores vazios.
 * `false` também é ignorado, então um filtro booleano desligado não vai para a URL.
 */
export function montarConsulta(parametros: object): string {
    const pares = Object.entries(parametros)
        .filter(([, valor]) => valor !== undefined && valor !== null && valor !== '' && valor !== false)
        .map(([chave, valor]) => [chave, String(valor)] as [string, string]);
    return pares.length > 0 ? `?${new URLSearchParams(pares)}` : '';
}
