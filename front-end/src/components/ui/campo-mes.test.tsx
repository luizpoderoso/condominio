import { fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { CampoMes } from '@/components/ui/campo-mes';
import { Label } from '@/components/ui/label';

const campoDoMes = () => screen.getByLabelText('Mês de referência') as HTMLSelectElement;
const campoDoAno = () => screen.getByLabelText('Ano') as HTMLSelectElement;

/** Renderiza o campo com o rótulo da tela e o estado controlado, como nas páginas. */
function renderizar(valorInicial = '', props: { min?: string; max?: string } = {}) {
    const aoAlterar = vi.fn();
    function Tela() {
        const [mes, setMes] = useState(valorInicial);
        return (
            <>
                <Label htmlFor="mes">Mês de referência</Label>
                <CampoMes id="mes" value={mes} onChange={(novo) => { aoAlterar(novo); setMes(novo); }} {...props} />
                <button onClick={() => setMes('')}>Limpar</button>
                <button onClick={() => setMes('2025-03')}>Preencher</button>
            </>
        );
    }
    render(<Tela />);
    return aoAlterar;
}

describe('CampoMes', () => {
    it('liga o rótulo da tela ao select do mês e mostra o valor recebido', () => {
        renderizar('2026-11');

        expect(campoDoMes().value).toBe('11');
        expect(campoDoAno().value).toBe('2026');
    });

    it('só devolve o valor AAAA-MM quando mês e ano estão escolhidos', () => {
        const aoAlterar = renderizar();

        fireEvent.change(campoDoMes(), { target: { value: '04' } });
        expect(aoAlterar).not.toHaveBeenCalled();

        fireEvent.change(campoDoAno(), { target: { value: '2026' } });
        expect(aoAlterar).toHaveBeenLastCalledWith('2026-04');
    });

    it('devolve vazio quando o mês ou o ano é desmarcado, mantendo a outra parte escolhida', () => {
        const aoAlterar = renderizar('2026-11');

        fireEvent.change(campoDoAno(), { target: { value: '' } });

        expect(aoAlterar).toHaveBeenLastCalledWith('');
        expect(campoDoMes().value).toBe('11');
    });

    it('acompanha o valor alterado pela tela (limpeza e preenchimento)', () => {
        renderizar('2026-11');

        fireEvent.click(screen.getByText('Limpar'));
        expect(campoDoMes().value).toBe('');
        expect(campoDoAno().value).toBe('');

        fireEvent.click(screen.getByText('Preencher'));
        expect(campoDoMes().value).toBe('03');
        expect(campoDoAno().value).toBe('2025');
    });

    it('oferece só os anos da faixa e desabilita os meses fora dela nas pontas', () => {
        renderizar('2024-05', { min: '2024-03', max: '2025-10' });

        const anos = Array.from(campoDoAno().options).map((opcao) => opcao.value).filter(Boolean);
        expect(anos).toEqual(['2024', '2025']);

        const janeiro = Array.from(campoDoMes().options).find((opcao) => opcao.value === '01')!;
        const marco = Array.from(campoDoMes().options).find((opcao) => opcao.value === '03')!;
        expect(janeiro.disabled).toBe(true);
        expect(marco.disabled).toBe(false);
    });

    it('usa a faixa padrão de anos (2000 a 2100) quando a tela não informa', () => {
        renderizar();

        const anos = Array.from(campoDoAno().options).map((opcao) => opcao.value).filter(Boolean);
        expect(anos[0]).toBe('2000');
        expect(anos[anos.length - 1]).toBe('2100');
    });
});
