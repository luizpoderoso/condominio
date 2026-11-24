import { fireEvent, render, screen, within } from '@testing-library/react';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { CampoMes } from '@/components/ui/campo-mes';
import { Label } from '@/components/ui/label';
import { abrirCalendarioDeMes, escolherMes } from '@/test/utils';

const campo = () => screen.getByLabelText('Mês de referência');
const botaoDoMes = (calendario: HTMLElement, nome: string) => within(calendario).getByRole('button', { name: nome });

/** Renderiza o campo com o rótulo da tela e o estado controlado, como nas páginas. */
function renderizar(valorInicial = '') {
    const aoAlterar = vi.fn();
    function Tela() {
        const [mes, setMes] = useState(valorInicial);
        return (
            <>
                <Label htmlFor="mes">Mês de referência</Label>
                <CampoMes id="mes" value={mes} onChange={(novo) => { aoAlterar(novo); setMes(novo); }} />
            </>
        );
    }
    render(<Tela />);
    return aoAlterar;
}

describe('CampoMes', () => {
    beforeEach(() => {
        vi.useFakeTimers({ toFake: ['Date'] });
        vi.setSystemTime(new Date(2026, 10, 24)); // 24/11/2026
    });
    afterEach(() => vi.useRealTimers());

    it('liga o rótulo da tela ao campo e mostra o mês escolhido por extenso', () => {
        renderizar('2026-11');

        expect(campo().textContent).toContain('Novembro de 2026');
    });

    it('mostra o texto de espera quando nenhum mês está escolhido', () => {
        renderizar();

        expect(campo().textContent).toContain('Selecione o mês');
    });

    it('abre no ano do mês escolhido, com ele marcado', () => {
        renderizar('2024-03');

        const calendario = abrirCalendarioDeMes(campo());

        expect(within(calendario).getByText('2024')).toBeTruthy();
        expect(botaoDoMes(calendario, 'Março de 2024').getAttribute('aria-pressed')).toBe('true');
    });

    it('abre no ano atual quando nenhum mês está escolhido', () => {
        renderizar();

        expect(within(abrirCalendarioDeMes(campo())).getByText('2026')).toBeTruthy();
    });

    it('devolve AAAA-MM ao clicar num mês e fecha o calendário', () => {
        const aoAlterar = renderizar();

        fireEvent.click(botaoDoMes(abrirCalendarioDeMes(campo()), 'Abril de 2026'));

        expect(aoAlterar).toHaveBeenLastCalledWith('2026-04');
        expect(screen.queryByRole('dialog', { name: 'Escolher mês' })).toBeNull();
        expect(campo().textContent).toContain('Abril de 2026');
    });

    it('navega entre os anos sem limite fixo', () => {
        const aoAlterar = renderizar('2026-11');

        escolherMes(campo(), '2105-01');

        expect(aoAlterar).toHaveBeenLastCalledWith('2105-01');
    });

    it('limpa o campo e escolhe o mês atual pelos atalhos', () => {
        const aoAlterar = renderizar('2024-03');

        fireEvent.click(within(abrirCalendarioDeMes(campo())).getByRole('button', { name: 'Limpar' }));
        expect(aoAlterar).toHaveBeenLastCalledWith('');

        fireEvent.click(within(abrirCalendarioDeMes(campo())).getByRole('button', { name: 'Este mês' }));
        expect(aoAlterar).toHaveBeenLastCalledWith('2026-11');
    });
});
