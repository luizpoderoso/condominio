import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lerSessao } from './sessaoArmazenada';
import { AuthProvider, useAuth } from './AuthProvider';
import { apiRequest } from '@/services/api';
import { iniciarSessaoDeTeste, simularApi, tokenQueExpiraEm } from '@/test/utils';

function EstadoDaSessao() {
    const { sessao, avisoLogin } = useAuth();
    return (
        <>
            <p>{sessao ? 'logado' : 'deslogado'}</p>
            {sessao && <p>{sessao.usuario.nomeCompleto}</p>}
            {avisoLogin && <p>{avisoLogin}</p>}
        </>
    );
}

const renderizar = () => render(<AuthProvider><EstadoDaSessao /></AuthProvider>);

describe('AuthProvider: renovação e expiração da sessão', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('sessão salva com o token de acesso vencido continua logada, sem aviso', () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        renderizar();

        screen.getByText('logado');
        expect(screen.queryByText(/sessão expirou/)).toBeNull();
        expect(lerSessao()).not.toBeNull();
    });

    it('recebe a sessão nova quando o cliente HTTP renova o token', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        const tokenNovo = tokenQueExpiraEm(60 * 60_000, { nomeCompleto: 'Maria Souza Lima' });
        simularApi({
            'POST /api/auth/atualizar': { status: 200, corpo: { token: tokenNovo, refreshToken: 'refresh-novo', papel: 'MORADOR' } },
            'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [] },
        });
        renderizar();

        await act(async () => { await apiRequest('/espacos-de-lazer/ativos'); });

        screen.getByText('logado');
        screen.getByText('Maria Souza Lima');
    });

    it('desloga e avisa quando a renovação é recusada pelo servidor', async () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        simularApi({ 'POST /api/auth/atualizar': { status: 401 } });
        renderizar();

        await act(async () => { await apiRequest('/espacos-de-lazer/ativos').catch(() => undefined); });

        screen.getByText('deslogado');
        screen.getByText('Sua sessão expirou. Entre novamente.');
        expect(lerSessao()).toBeNull();
    });
});
