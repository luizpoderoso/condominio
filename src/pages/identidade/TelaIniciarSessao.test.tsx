import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '@/auth/AuthProvider';
import TelaIniciarSessao from './TelaIniciarSessao';
import { simularApi } from '@/test/utils';

const agir = (interacao: () => void) => act(async () => interacao());

const tokenValido = `header.${btoa(JSON.stringify({
    sub: 'user-1',
    nomeCompleto: 'Joao Silva',
    email: 'joao@teste.com',
    cpf: '12345678900',
    papel: 'SINDICO',
}))}.signature`;

function renderizarLogin() {
    return render(
        <AuthProvider>
            <MemoryRouter initialEntries={['/login']}>
                <Routes>
                    <Route path="/login" element={<TelaIniciarSessao />} />
                    <Route path="/" element={<div>Painel Inicial</div>} />
                </Routes>
            </MemoryRouter>
        </AuthProvider>,
    );
}

async function enviarCredenciais() {
    await agir(() => {
        fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: 'joao@teste.com' } });
        fireEvent.change(screen.getByLabelText('Senha'), { target: { value: 'senha123' } });
        fireEvent.click(screen.getByRole('button', { name: /Continuar/ }));
    });
}

const loginComDoisPapeis = {
    'POST /api/auth/login': {
        status: 200,
        corpo: { preAuthToken: 'pre-auth-123', papeis: ['MORADOR', 'SINDICO'] },
    },
};

describe('TelaIniciarSessao', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('etapa 1 pede só e-mail e senha', () => {
        renderizarLogin();

        expect(screen.getByLabelText('E-mail')).toBeTruthy();
        expect(screen.getByLabelText('Senha')).toBeTruthy();
        expect(screen.queryByLabelText('Perfil')).toBeNull();
        expect(screen.getByRole('button', { name: /Continuar/ })).toBeTruthy();
    });

    it('etapa 2 lista apenas os papéis do usuário, sem nenhum selecionado', async () => {
        const fetchMock = simularApi(loginComDoisPapeis);
        renderizarLogin();

        await enviarCredenciais();

        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/login',
            expect.objectContaining({
                method: 'POST',
                body: JSON.stringify({ email: 'joao@teste.com', senha: 'senha123' }),
            }),
        );
        const select = (await screen.findByLabelText('Perfil')) as HTMLSelectElement;
        expect(select.value).toBe('');
        expect((screen.getByRole('option', { name: 'Selecione seu perfil...' }) as HTMLOptionElement).disabled).toBe(true);
        expect(screen.getByRole('option', { name: 'Morador' })).toBeTruthy();
        expect(screen.getByRole('option', { name: 'Síndico' })).toBeTruthy();
        expect(screen.queryByRole('option', { name: 'Porteiro' })).toBeNull();
        expect(screen.queryByRole('option', { name: 'Administrador' })).toBeNull();
        expect(screen.queryByLabelText('Senha')).toBeNull();
    });

    it('com um único papel, ele já vem selecionado', async () => {
        simularApi({
            'POST /api/auth/login': { status: 200, corpo: { preAuthToken: 'pre-auth-123', papeis: ['PORTEIRO'] } },
        });
        renderizarLogin();

        await enviarCredenciais();

        expect(((await screen.findByLabelText('Perfil')) as HTMLSelectElement).value).toBe('PORTEIRO');
    });

    it('troca o pré-auth pelo token do papel escolhido e redireciona', async () => {
        const fetchMock = simularApi({
            ...loginComDoisPapeis,
            'POST /api/auth/selecionar-papel': {
                status: 200,
                corpo: { token: tokenValido, refreshToken: 'refresh-123', papel: 'SINDICO' },
            },
        });
        renderizarLogin();

        await enviarCredenciais();
        await agir(() => {
            fireEvent.change(screen.getByLabelText('Perfil'), { target: { value: 'SINDICO' } });
            fireEvent.click(screen.getByRole('button', { name: /Entrar/ }));
        });

        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/selecionar-papel',
            expect.objectContaining({
                method: 'POST',
                body: JSON.stringify({ preAuthToken: 'pre-auth-123', papel: 'SINDICO' }),
            }),
        );
        expect(await screen.findByText('Painel Inicial')).toBeTruthy();
    });

    it('exibe mensagem de erro quando a API rejeita as credenciais', async () => {
        simularApi({
            'POST /api/auth/login': { status: 401, corpo: { detail: 'Credenciais inválidas' } },
        });
        renderizarLogin();

        await enviarCredenciais();

        expect(await screen.findByText('Credenciais inválidas')).toBeTruthy();
        expect(screen.queryByLabelText('Perfil')).toBeNull();
    });

    it('volta para a etapa 1 quando a pré-autenticação expira', async () => {
        simularApi({
            ...loginComDoisPapeis,
            'POST /api/auth/selecionar-papel': { status: 401 },
        });
        renderizarLogin();

        await enviarCredenciais();
        await agir(() => {
            fireEvent.change(screen.getByLabelText('Perfil'), { target: { value: 'MORADOR' } });
            fireEvent.click(screen.getByRole('button', { name: /Entrar/ }));
        });

        expect(await screen.findByText('Sua autenticação expirou. Entre novamente.')).toBeTruthy();
        expect(screen.getByLabelText('Senha')).toBeTruthy();
        expect((screen.getByLabelText('E-mail') as HTMLInputElement).value).toBe('joao@teste.com');
    });

    it('o botão Voltar retorna às credenciais', async () => {
        simularApi(loginComDoisPapeis);
        renderizarLogin();

        await enviarCredenciais();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Voltar/ })));

        expect(screen.getByLabelText('Senha')).toBeTruthy();
        expect(screen.queryByLabelText('Perfil')).toBeNull();
    });
});
