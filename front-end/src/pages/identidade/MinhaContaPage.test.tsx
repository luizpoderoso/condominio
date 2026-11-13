import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lerSessao } from '@/auth/sessaoArmazenada';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

async function confirmarInativacao() {
    await agir(() => fireEvent.click(screen.getByRole('button', { name: /Inativar minha conta/ })));
    const modal = screen.getByRole('dialog');
    await agir(() => fireEvent.click(within(modal).getByRole('button', { name: /Confirmar inativação/ })));
}

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Minha conta — inativar a própria conta', () => {
    it('exibe os dados do usuário logado', () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/minha-conta');

        expect(screen.getByRole('heading', { name: 'Minha conta' })).toBeTruthy();
        expect(screen.getAllByText('Maria Souza').length).toBeGreaterThan(0);
        expect(screen.getByText('maria@condominio.com')).toBeTruthy();
        expect(screen.getByText('000.000.000-00')).toBeTruthy();
    });

    it('pede confirmação e só chama a API ao confirmar', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({ 'POST /api/auth/inativar': { status: 200 } });
        renderizarApp('/minha-conta');

        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Inativar minha conta/ })));
        expect(screen.getByRole('dialog')).toBeTruthy();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Voltar' })));

        expect(screen.queryByRole('dialog')).toBeNull();
        expect(fetchMock).not.toHaveBeenCalled();
    });

    it('inativa a conta, encerra a sessão e mostra o aviso no login', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({ 'POST /api/auth/inativar': { status: 200 } });
        renderizarApp('/minha-conta');

        await confirmarInativacao();

        expect(fetchMock).toHaveBeenCalledWith('/api/auth/inativar', expect.objectContaining({ method: 'POST' }));
        expect(await screen.findByText(/Sua conta foi inativada/)).toBeTruthy();
        expect(screen.getByLabelText('E-mail')).toBeTruthy();
        expect(lerSessao()).toBeNull();
    });

    it('mantém a sessão e mostra o erro no modal quando há pendências financeiras', async () => {
        iniciarSessaoDeTeste();
        simularApi({
            'POST /api/auth/inativar': {
                status: 422,
                corpo: { detail: 'O usuário não pode inativar a conta se possuir pendências financeiras' },
            },
        });
        renderizarApp('/minha-conta');

        await confirmarInativacao();

        const modal = screen.getByRole('dialog');
        expect(within(modal).getByRole('alert').textContent).toContain('pendências financeiras');
        expect(lerSessao()).not.toBeNull();
    });
});
