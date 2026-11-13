import { act, fireEvent, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '@/auth/AuthProvider';
import LoginPage from './LoginPage';
import { simularApi } from '@/test/utils';

const agir = (interacao: () => void) => act(async () => interacao());

const tokenValido = `header.${btoa(JSON.stringify({
    sub: 'user-1',
    nomeCompleto: 'Joao Silva',
    email: 'joao@teste.com',
    cpf: '12345678900',
    papel: 'MORADOR',
}))}.signature`;

describe('LoginPage (UC01)', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('exibe os campos de email, senha e seleção de perfil com valor padrão desabilitado', () => {
        render(
            <AuthProvider>
                <MemoryRouter>
                    <LoginPage />
                </MemoryRouter>
            </AuthProvider>,
        );

        expect(screen.getByLabelText('E-mail')).toBeTruthy();
        expect(screen.getByLabelText('Senha')).toBeTruthy();
        const select = screen.getByLabelText('Perfil') as HTMLSelectElement;
        expect(select).toBeTruthy();
        expect(select.value).toBe('');

        const defaultOption = screen.getByRole('option', { name: 'Selecione seu perfil...' }) as HTMLOptionElement;
        expect(defaultOption.disabled).toBe(true);
        expect(screen.getByRole('option', { name: 'Morador' })).toBeTruthy();
        expect(screen.getByRole('option', { name: 'Porteiro' })).toBeTruthy();
        expect(screen.getByRole('option', { name: 'Síndico' })).toBeTruthy();
        expect(screen.getByRole('option', { name: 'Administrador' })).toBeTruthy();
    });

    it('valida as credenciais, troca o pré-auth pelo token do papel selecionado e redireciona', async () => {
        const fetchMock = simularApi({
            'POST /api/auth/login': {
                status: 200,
                corpo: { preAuthToken: 'pre-auth-123', papeis: ['MORADOR'] },
            },
            'POST /api/auth/selecionar-papel': {
                status: 200,
                corpo: {
                    token: tokenValido,
                    refreshToken: 'refresh-123',
                    papel: 'MORADOR',
                },
            },
        });

        render(
            <AuthProvider>
                <MemoryRouter initialEntries={['/login']}>
                    <Routes>
                        <Route path="/login" element={<LoginPage />} />
                        <Route path="/" element={<div>Painel Inicial</div>} />
                    </Routes>
                </MemoryRouter>
            </AuthProvider>,
        );

        await agir(() => {
            fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: 'joao@teste.com' } });
            fireEvent.change(screen.getByLabelText('Senha'), { target: { value: 'senha123' } });
            fireEvent.change(screen.getByLabelText('Perfil'), { target: { value: 'MORADOR' } });
            fireEvent.click(screen.getByRole('button', { name: /Entrar/ }));
        });

        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/login',
            expect.objectContaining({
                method: 'POST',
                body: JSON.stringify({ email: 'joao@teste.com', senha: 'senha123' }),
            }),
        );
        expect(fetchMock).toHaveBeenCalledWith(
            '/api/auth/selecionar-papel',
            expect.objectContaining({
                method: 'POST',
                body: JSON.stringify({ preAuthToken: 'pre-auth-123', papel: 'MORADOR' }),
            }),
        );
        expect(await screen.findByText('Painel Inicial')).toBeTruthy();
    });

    it('exibe mensagem de erro quando a API rejeita as credenciais', async () => {
        simularApi({
            'POST /api/auth/login': {
                status: 401,
                corpo: { detail: 'Credenciais inválidas' },
            },
        });

        render(
            <AuthProvider>
                <MemoryRouter initialEntries={['/login']}>
                    <LoginPage />
                </MemoryRouter>
            </AuthProvider>,
        );

        await agir(() => {
            fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: 'joao@teste.com' } });
            fireEvent.change(screen.getByLabelText('Senha'), { target: { value: 'senha123' } });
            fireEvent.change(screen.getByLabelText('Perfil'), { target: { value: 'SINDICO' } });
            fireEvent.click(screen.getByRole('button', { name: /Entrar/ }));
        });

        expect(await screen.findByText('Credenciais inválidas')).toBeTruthy();
    });
});
