import {
    lerSessao,
    MENSAGEM_SESSAO_EXPIRADA,
    montarSessao,
    notificarSessaoExpirada,
    notificarSessaoRenovada,
    tokenExpirado,
} from '@/auth/sessaoArmazenada';
import type { Sessao, SessaoAutorizada } from '@/services/identidade/tipos';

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
 * Em toda requisição com sessão ativa, envia `Authorization: Bearer <token>`.
 *
 * Se o token de acesso já expirou, a sessão é renovada com o refresh token antes do envio.
 * Se a API responder 401 numa requisição autenticada, a sessão é renovada e a requisição repetida uma vez.
 * Quando a renovação é recusada pelo servidor, a sessão é encerrada e o usuário volta ao login.
 */
export async function apiRequest<T>(caminho: string, opcoes: OpcoesRequisicao = {}): Promise<T> {
    const { mensagens = {} } = opcoes;
    let sessao = lerSessao();
    if (sessao && tokenExpirado(sessao.token)) sessao = await renovarOuEncerrar(sessao);

    let resposta = await enviar(caminho, opcoes, sessao);
    if (resposta.status === 401 && sessao) {
        sessao = await renovarOuEncerrar(sessao);
        resposta = await enviar(caminho, opcoes, sessao);
        if (resposta.status === 401) notificarSessaoExpirada();
    }

    if (!resposta.ok) {
        const detail = await lerDetalhe(resposta);
        const mensagem = detail ?? mensagens[resposta.status] ?? MENSAGENS_PADRAO[resposta.status];
        throw new ErroServico(resposta.status, mensagem ?? `Erro inesperado (HTTP ${resposta.status}).`);
    }

    // 204 No Content (ex.: logout) e endpoints `void` do Spring (200 sem corpo) não têm JSON
    if (resposta.status === 204) return undefined as T;
    const texto = await resposta.text();
    return (texto ? JSON.parse(texto) : undefined) as T;
}

async function enviar(caminho: string, opcoes: OpcoesRequisicao, sessao: Sessao | null): Promise<Response> {
    const { method = 'GET', body } = opcoes;
    const headers: Record<string, string> = { Accept: 'application/json' };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (sessao) headers.Authorization = `Bearer ${sessao.token}`;

    try {
        return await fetch(`${API_URL}${caminho}`, {
            method,
            headers,
            body: body !== undefined ? JSON.stringify(body) : undefined,
        });
    } catch {
        throw new ErroServico(0, MENSAGENS_PADRAO[0]!);
    }
}

// ---------- renovação da sessão ----------

/** Renovação em andamento, compartilhada pelas requisições simultâneas: o refresh token só pode ser usado uma vez. */
let renovacaoEmAndamento: Promise<Sessao | null> | null = null;

async function renovarOuEncerrar(sessaoUsada: Sessao): Promise<Sessao> {
    renovacaoEmAndamento ??= renovarSessao(sessaoUsada).finally(() => { renovacaoEmAndamento = null; });
    const nova = await renovacaoEmAndamento;
    if (!nova) {
        notificarSessaoExpirada();
        throw new ErroServico(401, MENSAGEM_SESSAO_EXPIRADA);
    }
    return nova;
}

/**
 * POST /auth/atualizar — troca o refresh token por um novo par de tokens.
 * Devolve null quando o servidor recusa a renovação; falhas de rede e erros 5xx sobem sem encerrar a sessão.
 */
async function renovarSessao(sessaoUsada: Sessao): Promise<Sessao | null> {
    const atual = lerSessao();
    if (!atual) return null;
    // Outra aba já renovou a sessão: aproveita o token dela em vez de usar um refresh token revogado
    if (atual.token !== sessaoUsada.token && !tokenExpirado(atual.token)) return atual;

    const resposta = await enviar('/auth/atualizar', { method: 'POST', body: { refreshToken: atual.refreshToken } }, null);
    if (resposta.status >= 500) throw new ErroServico(resposta.status, MENSAGENS_PADRAO[500]!);
    if (!resposta.ok) return null;

    const nova = montarSessao((await resposta.json()) as SessaoAutorizada);
    notificarSessaoRenovada(nova);
    return nova;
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
