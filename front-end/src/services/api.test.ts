import { afterEach, describe, expect, it, vi } from 'vitest';
import { aoExpirarSessao, lerSessao } from '@/auth/sessaoArmazenada';
import { iniciarSessaoDeTeste, simularApi, tokenQueExpiraEm } from '@/test/utils';
import { apiRequest } from './api';

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('apiRequest', () => {
    it('envia o token, o perfil e o id do usuário da sessão', async () => {
        iniciarSessaoDeTeste('MORADOR');
        const fetchMock = simularApi({ 'GET /api/espacos': { status: 200, corpo: [] } });

        await apiRequest('/espacos');

        const [url, init] = fetchMock.mock.calls[0];
        expect(url).toBe('/api/espacos');
        expect(init?.headers).toMatchObject({
            Authorization: 'Bearer token-de-teste',
        });
    });

    it('não envia headers de autenticação sem sessão', async () => {
        const fetchMock = simularApi({ 'POST /api/auth/login': { status: 200, corpo: {} } });

        await apiRequest('/auth/login', { method: 'POST', body: { email: 'a@b.com', senha: 'x' } });

        expect(fetchMock.mock.calls[0][1]?.headers).not.toHaveProperty('Authorization');
    });

    it('encerra a sessão quando a API responde 401', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        simularApi({ 'GET /api/espacos/reservas': { status: 401 } });
        const ouvinte = vi.fn();
        const cancelar = aoExpirarSessao(ouvinte);

        await expect(apiRequest('/espacos/reservas')).rejects.toMatchObject({ status: 401 });

        expect(lerSessao()).toBeNull();
        expect(ouvinte).toHaveBeenCalled();
        cancelar();
    });

    it('com o token expirado, encerra a sessão sem enviar a requisição', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        const fetchMock = simularApi({});
        const ouvinte = vi.fn();
        const cancelar = aoExpirarSessao(ouvinte);

        await expect(apiRequest('/espacos')).rejects.toMatchObject({ status: 401, message: 'Sua sessão expirou. Entre novamente.' });

        expect(fetchMock).not.toHaveBeenCalled();
        expect(lerSessao()).toBeNull();
        expect(ouvinte).toHaveBeenCalled();
        cancelar();
    });

    it('com o token ainda válido, envia a requisição normalmente', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(60 * 60_000));
        const fetchMock = simularApi({ 'GET /api/espacos': { status: 200, corpo: [] } });

        await expect(apiRequest('/espacos')).resolves.toEqual([]);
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
        await expect(apiRequest('/espacos')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/conectar ao servidor/) });
    });
});
