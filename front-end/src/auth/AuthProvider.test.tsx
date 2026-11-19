import { act, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lerSessao } from './sessaoArmazenada';
import { AuthProvider, useAuth } from './AuthProvider';
import { iniciarSessaoDeTeste, tokenQueExpiraEm } from '@/test/utils';

function EstadoDaSessao() {
    const { sessao, avisoLogin } = useAuth();
    return (
        <>
            <p>{sessao ? 'logado' : 'deslogado'}</p>
            {avisoLogin && <p>{avisoLogin}</p>}
        </>
    );
}

const renderizar = () => render(<AuthProvider><EstadoDaSessao /></AuthProvider>);

describe('AuthProvider: expiração da sessão', () => {
    afterEach(() => {
        vi.useRealTimers();
        localStorage.clear();
    });

    it('encerra a sessão e avisa no instante em que o token expira', () => {
        vi.useFakeTimers();
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(60_000));
        renderizar();
        screen.getByText('logado');

        act(() => vi.advanceTimersByTime(30_000));
        screen.getByText('logado');

        act(() => vi.advanceTimersByTime(30_000));
        screen.getByText('deslogado');
        screen.getByText('Sua sessão expirou. Entre novamente.');
        expect(lerSessao()).toBeNull();
    });

    it('sessão salva com token já vencido começa deslogada, com aviso, e some do navegador', () => {
        iniciarSessaoDeTeste('MORADOR', tokenQueExpiraEm(-60_000));
        renderizar();

        screen.getByText('deslogado');
        screen.getByText('Sua sessão expirou. Entre novamente.');
        expect(lerSessao()).toBeNull();
    });

    it('sessão com token ilegível continua (o servidor decide) e não mostra aviso', () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizar();

        screen.getByText('logado');
        expect(screen.queryByText(/sessão expirou/)).toBeNull();
    });
});
