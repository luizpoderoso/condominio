import { act, fireEvent, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lerSessao } from '@/auth/sessaoArmazenada';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const usuario = { id: 'usuario-1', nomeCompleto: 'Maria Souza', email: 'maria@condominio.com' };

async function preencherLogin(email = 'maria@condominio.com', senha = 'senha123') {
    fireEvent.change(screen.getByLabelText('E-mail'), { target: { value: email } });
    fireEvent.change(screen.getByLabelText('Senha'), { target: { value: senha } });
    await act(async () => fireEvent.click(screen.getByRole('button', { name: /Entrar/ })));
}

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('UC01 — Iniciar Sessão', () => {
    it('sem sessão, qualquer rota leva ao login', () => {
        renderizarApp('/reservas');
        expect(screen.getByRole('button', { name: /Entrar/ })).toBeTruthy();
    });

    it('com um único papel, entra direto no painel', async () => {
        const fetchMock = simularApi({
            'POST /api/auth/login': { status: 200, corpo: { token: 'abc', usuario, papeis: ['MORADOR'] } },
        });
        renderizarApp('/login');

        await preencherLogin();

        expect(await screen.findByRole('heading', { name: 'Olá, Maria' })).toBeTruthy();
        expect(JSON.parse(String(fetchMock.mock.calls[0][1]?.body))).toEqual({ email: 'maria@condominio.com', senha: 'senha123' });
        expect(lerSessao()).toMatchObject({ token: 'abc', perfilAtivo: 'MORADOR' });
    });

    it('com vários papéis, pede a escolha do perfil', async () => {
        simularApi({
            'POST /api/auth/login': { status: 200, corpo: { token: 'abc', usuario, papeis: ['MORADOR', 'SINDICO'] } },
        });
        renderizarApp('/login');

        await preencherLogin();
        fireEvent.click(await screen.findByRole('button', { name: /Síndico/ }));

        expect(await screen.findByText('Síndico', { selector: 'strong' })).toBeTruthy();
        expect(lerSessao()?.perfilAtivo).toBe('SINDICO');
    });

    it('mostra o erro de credenciais inválidas', async () => {
        simularApi({ 'POST /api/auth/login': { status: 401 } });
        renderizarApp('/login');

        await preencherLogin();

        expect((await screen.findByRole('alert')).textContent).toBe('E-mail ou senha inválidos.');
        expect(lerSessao()).toBeNull();
    });

    it('mostra o erro de usuário inativo', async () => {
        simularApi({ 'POST /api/auth/login': { status: 403 } });
        renderizarApp('/login');

        await preencherLogin();

        expect((await screen.findByRole('alert')).textContent).toMatch(/inativo/);
    });
});

describe('Sessão ativa', () => {
    it('RF12: bloqueia a tela que o perfil ativo não pode acessar', () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/reservas/nova');
        expect(screen.getByRole('alert').textContent).toMatch(/não tem permissão/);
    });

    it('o menu mostra só as funcionalidades do perfil ativo', () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/');
        const menu = screen.getByRole('navigation', { name: 'Menu principal' });
        expect(menu.textContent).toContain('Reservas');
        expect(menu.textContent).not.toContain('Solicitar reserva');
    });

    it('sem perfil escolhido, vai para a seleção de perfil', () => {
        iniciarSessaoDeTeste(null, ['MORADOR', 'PORTEIRO']);
        renderizarApp('/');
        expect(screen.getByText('Com qual perfil você quer entrar?')).toBeTruthy();
    });

    it('Sair encerra a sessão no servidor e volta ao login', async () => {
        iniciarSessaoDeTeste('MORADOR');
        const fetchMock = simularApi({ 'POST /api/auth/logout': { status: 204 } });
        renderizarApp('/');

        await act(async () => fireEvent.click(screen.getByRole('button', { name: /Sair/ })));

        expect(fetchMock).toHaveBeenCalledWith('/api/auth/logout', expect.objectContaining({ method: 'POST' }));
        expect(screen.getByRole('button', { name: /Entrar/ })).toBeTruthy();
        expect(lerSessao()).toBeNull();
    });
});
