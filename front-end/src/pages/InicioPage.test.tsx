import { screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { iniciarSessaoDeTeste, renderizarApp } from '@/test/utils';

const secoes = () => screen.getAllByRole('region');
const titulosDaSecao = (secao: HTMLElement) =>
    within(secao).getAllByRole('heading', { level: 3 }).map((titulo) => titulo.textContent);

describe('InicioPage', () => {
    afterEach(() => {
        vi.unstubAllGlobals();
        localStorage.clear();
    });

    it('agrupa os cartões por módulo, na mesma ordem do menu lateral', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/');
        await screen.findByRole('heading', { level: 1 });

        expect(secoes().map((secao) => secao.getAttribute('aria-labelledby'))).toEqual([
            'grupo-IDENTIDADE', 'grupo-ESPAÇOS', 'grupo-COMUNICAÇÃO', 'grupo-FINANÇAS', 'grupo-PORTARIA',
        ]);
        expect(titulosDaSecao(screen.getByRole('region', { name: 'IDENTIDADE' }))).toEqual(['Usuários', 'Vínculos habitacionais']);
    });

    it('mostra só os módulos e cartões do perfil ativo', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/');
        await screen.findByRole('heading', { level: 1 });

        expect(screen.queryByRole('region', { name: 'IDENTIDADE' })).toBeNull();
        const espacos = screen.getByRole('region', { name: 'ESPAÇOS' });
        expect(titulosDaSecao(espacos)).toEqual(['Reservas', 'Solicitar reserva', 'Espaços de lazer']);
        expect(within(espacos).getByRole('link', { name: /Solicitar reserva/ }).getAttribute('href')).toBe('/reservas/nova');
    });
});
