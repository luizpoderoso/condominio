import { afterEach, describe, expect, it, vi } from 'vitest';
import { aoExpirarSessao, aoRenovarSessao, lerSessao } from '@/auth/sessaoArmazenada';
import { iniciarSessaoDeTeste, simularApi, tokenQueExpiraEm } from '@/test/utils';
import { apiRequest } from './api';

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('apiRequest', () => {
    it('envia o token, o perfil e o id do usuário da sessão', async () => {
        iniciarSessaoDeTeste('MORADOR');
        const fetchMock = simularApi({ 'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [] } });

        await apiRequest('/espacos-de-lazer/ativos');

        const [url, init] = fetchMock.mock.calls[0];
        expect(url).toBe('/api/espacos-de-lazer/ativos');
        expect(init?.headers).toMatchObject({
            Authorization: 'Bearer token-de-teste',
        });
    });

    it('não envia headers de autenticação sem sessão', async () => {
        const fetchMock = simularApi({ 'POST /api/auth/login': { status: 200, corpo: {} } });

        await apiRequest('/auth/login', { method: 'POST', body: { email: 'a@b.com', senha: 'x' } });

        expect(fetchMock.mock.calls[0][1]?.headers).not.toHaveProperty('Authorization');
    });

    it('sem sessão, um 401 não tenta renovar nada', async () => {
        const fetchMock = simularApi({ 'POST /api/auth/login': { status: 401 } });

        await expect(apiRequest('/auth/login', { method: 'POST', body: {} })).rejects.toMatchObject({ status: 401 });
        expect(fetchMock).toHaveBeenCalledTimes(1);
    });

    it('com o token ainda válido, envia a requisição normalmente', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(60 * 60_000));
        const fetchMock = simularApi({ 'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [] } });

        await expect(apiRequest('/espacos-de-lazer/ativos')).resolves.toEqual([]);
        expect(fetchMock).toHaveBeenCalledTimes(1);
    });

    it('usa o "detail" do ProblemDetail quando a API envia', async () => {
        simularApi({ 'PATCH /api/x': { status: 422, corpo: { detail: 'Esta reserva já está cancelada.' } } });
        await expect(apiRequest('/x', { method: 'PATCH' })).rejects.toMatchObject({ status: 422, message: 'Esta reserva já está cancelada.' });
    });

    it('usa a mensagem da operação e, por último, a mensagem padrão do código HTTP', async () => {
        simularApi({ 'GET /api/x': { status: 409 } });
        await expect(apiRequest('/x', { mensagens: { 409: 'Turno ocupado.' } })).rejects.toMatchObject({ message: 'Turno ocupado.' });
        await expect(apiRequest('/x')).rejects.toMatchObject({ message: expect.stringMatching(/conflita/) });
    });

    it('trata falha de rede como status 0', async () => {
        vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('Failed to fetch'); }));
        await expect(apiRequest('/espacos-de-lazer/ativos')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/conectar ao servidor/) });
    });
});

describe('apiRequest: renovação da sessão', () => {
    const tokenNovo = tokenQueExpiraEm(60 * 60_000, { nomeCompleto: 'Maria Souza Lima', email: 'maria@condominio.com', cpf: '00000000000' });
    const renovada = { status: 200, corpo: { token: tokenNovo, refreshToken: 'refresh-novo', papel: 'MORADOR' } };

    it('com o token expirado, renova a sessão antes de enviar a requisição', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        const fetchMock = simularApi({ 'POST /api/auth/atualizar': renovada, 'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [] } });
        const ouvinte = vi.fn();
        const cancelar = aoRenovarSessao(ouvinte);

        await expect(apiRequest('/espacos-de-lazer/ativos')).resolves.toEqual([]);

        const [[urlRefresh, initRefresh], [urlRequisicao, initRequisicao]] = fetchMock.mock.calls;
        expect(urlRefresh).toBe('/api/auth/atualizar');
        expect(JSON.parse(String(initRefresh?.body))).toEqual({ refreshToken: 'refresh-token-de-teste' });
        expect(initRefresh?.headers).not.toHaveProperty('Authorization');
        expect(urlRequisicao).toBe('/api/espacos-de-lazer/ativos');
        expect(initRequisicao?.headers).toMatchObject({ Authorization: `Bearer ${tokenNovo}` });

        expect(lerSessao()).toMatchObject({ token: tokenNovo, refreshToken: 'refresh-novo', usuario: { nomeCompleto: 'Maria Souza Lima' } });
        expect(ouvinte).toHaveBeenCalledWith(expect.objectContaining({ token: tokenNovo }));
        cancelar();
    });

    it('com a sessão expirada no servidor, encerra a sessão sem enviar a requisição', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        const fetchMock = simularApi({ 'POST /api/auth/atualizar': { status: 401 } });
        const ouvinte = vi.fn();
        const cancelar = aoExpirarSessao(ouvinte);

        await expect(apiRequest('/espacos-de-lazer/ativos')).rejects.toMatchObject({ status: 401, message: 'Sua sessão expirou. Entre novamente.' });

        expect(fetchMock).toHaveBeenCalledTimes(1);
        expect(lerSessao()).toBeNull();
        expect(ouvinte).toHaveBeenCalled();
        cancelar();
    });

    it('requisições simultâneas com o token expirado fazem um único refresh', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        const fetchMock = simularApi({
            'POST /api/auth/atualizar': renovada,
            'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [] },
            'GET /api/reservas': { status: 200, corpo: [] },
        });

        await Promise.all([apiRequest('/espacos-de-lazer/ativos'), apiRequest('/reservas')]);

        expect(fetchMock.mock.calls.filter(([url]) => url === '/api/auth/atualizar')).toHaveLength(1);
        expect(fetchMock).toHaveBeenCalledTimes(3);
    });

    it('quando a API responde 401, renova a sessão e repete a requisição', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        const respostas = [new Response(null, { status: 401 }), new Response(JSON.stringify([]), { status: 200 })];
        const fetchMock = vi.fn(async (url: string) =>
            url === '/api/auth/atualizar' ? new Response(JSON.stringify(renovada.corpo), { status: 200 }) : respostas.shift()!);
        vi.stubGlobal('fetch', fetchMock);

        await expect(apiRequest('/reservas')).resolves.toEqual([]);

        expect(fetchMock.mock.calls.map(([url]) => url)).toEqual(['/api/reservas', '/api/auth/atualizar', '/api/reservas']);
        expect(lerSessao()?.token).toBe(tokenNovo);
    });

    it('encerra a sessão quando a API continua respondendo 401 depois da renovação', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        const fetchMock = simularApi({ 'POST /api/auth/atualizar': renovada, 'GET /api/reservas': { status: 401 } });
        const ouvinte = vi.fn();
        const cancelar = aoExpirarSessao(ouvinte);

        await expect(apiRequest('/reservas')).rejects.toMatchObject({ status: 401 });

        expect(fetchMock).toHaveBeenCalledTimes(3);
        expect(lerSessao()).toBeNull();
        expect(ouvinte).toHaveBeenCalled();
        cancelar();
    });

    it('não encerra a sessão quando o refresh falha por erro de rede', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        vi.stubGlobal('fetch', vi.fn(async () => { throw new TypeError('Failed to fetch'); }));
        const ouvinte = vi.fn();
        const cancelar = aoExpirarSessao(ouvinte);

        await expect(apiRequest('/espacos-de-lazer/ativos')).rejects.toMatchObject({ status: 0 });

        expect(lerSessao()).not.toBeNull();
        expect(ouvinte).not.toHaveBeenCalled();
        cancelar();
    });

    it('aproveita a sessão já renovada por outra aba em vez de usar o refresh token de novo', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        const fetchMock = vi.fn(async (_url: string, init?: RequestInit) => {
            if ((init?.headers as Record<string, string>).Authorization === 'Bearer token-de-teste') {
                iniciarSessaoDeTeste('PORTEIRO', tokenNovo);
                return new Response(null, { status: 401 });
            }
            return new Response(JSON.stringify([]), { status: 200 });
        });
        vi.stubGlobal('fetch', fetchMock);

        await expect(apiRequest('/reservas')).resolves.toEqual([]);

        expect(fetchMock.mock.calls.map(([url]) => url)).not.toContain('/api/auth/atualizar');
        expect(fetchMock.mock.calls[1][1]?.headers).toMatchObject({ Authorization: `Bearer ${tokenNovo}` });
    });
});
