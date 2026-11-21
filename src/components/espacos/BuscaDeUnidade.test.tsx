import { fireEvent, render, screen } from '@testing-library/react';
import { useState } from 'react';
import { describe, expect, it, vi } from 'vitest';
import { BuscaDeUnidade } from './BuscaDeUnidade';

const unidades = Array.from({ length: 12 }, (_, i) => ({ id: `u${i + 1}`, nome: String(101 + i), bloco: i % 2 ? 'B' : 'A' }));

/** Renderiza o campo dentro de um formulário, guardando o valor escolhido como a tela faz. */
function renderizar() {
    const aoSelecionar = vi.fn();
    const aoEnviar = vi.fn((e: React.FormEvent) => e.preventDefault());
    function Tela() {
        const [valor, setValor] = useState('');
        return (
            <form onSubmit={aoEnviar}>
                <label htmlFor="unidade">Unidade</label>
                <BuscaDeUnidade id="unidade" unidades={unidades} valor={valor}
                    aoSelecionar={(id) => { setValor(id); aoSelecionar(id); }} />
            </form>
        );
    }
    render(<Tela />);
    return { campo: screen.getByRole('combobox', { name: 'Unidade' }) as HTMLInputElement, aoSelecionar, aoEnviar };
}

const digitar = (campo: HTMLElement, texto: string) => {
    fireEvent.focus(campo);
    fireEvent.change(campo, { target: { value: texto } });
};
const opcoes = () => screen.queryAllByRole('option').map((opcao) => opcao.textContent);

describe('BuscaDeUnidade', () => {
    it('não mostra sugestões antes de digitar', () => {
        const { campo } = renderizar();
        fireEvent.focus(campo);
        expect(screen.queryByRole('listbox')).toBeNull();
    });

    it('filtra enquanto digita', () => {
        const { campo } = renderizar();
        digitar(campo, '104');
        expect(opcoes()).toEqual(['104 – Bloco B']);
    });

    it('escolhe com o mouse e mostra a unidade no campo', () => {
        const { campo, aoSelecionar } = renderizar();
        digitar(campo, '103');
        fireEvent.click(screen.getByRole('option', { name: '103 – Bloco A' }));

        expect(aoSelecionar).toHaveBeenLastCalledWith('u3');
        expect(campo.value).toBe('103 – Bloco A');
        expect(screen.queryByRole('listbox')).toBeNull();
    });

    it('escolhe com as setas e Enter, sem enviar o formulário', () => {
        const { campo, aoSelecionar, aoEnviar } = renderizar();
        digitar(campo, 'bloco a');
        fireEvent.keyDown(campo, { key: 'ArrowDown' });
        expect(campo.getAttribute('aria-activedescendant')).toBe('unidade-sugestoes-u3');
        fireEvent.keyDown(campo, { key: 'Enter' });

        expect(aoSelecionar).toHaveBeenLastCalledWith('u3');
        expect(aoEnviar).not.toHaveBeenCalled();
    });

    it('Esc fecha a lista', () => {
        const { campo } = renderizar();
        digitar(campo, '10');
        fireEvent.keyDown(campo, { key: 'Escape' });
        expect(screen.queryByRole('listbox')).toBeNull();
    });

    it('voltar a digitar desfaz a escolha', () => {
        const { campo, aoSelecionar } = renderizar();
        digitar(campo, '105');
        fireEvent.click(screen.getByRole('option', { name: '105 – Bloco A' }));
        fireEvent.change(campo, { target: { value: '10' } });

        expect(aoSelecionar).toHaveBeenLastCalledWith('');
    });

    it('mostra no máximo 8 sugestões e avisa que há mais', () => {
        const { campo } = renderizar();
        digitar(campo, '1');
        expect(opcoes()).toHaveLength(8);
        expect(screen.getByText(/Mostrando 8 de 12 unidades/)).toBeTruthy();
    });

    it('avisa quando nada é encontrado', () => {
        const { campo } = renderizar();
        digitar(campo, '999');
        expect(screen.getByText('Nenhuma unidade encontrada para “999”.')).toBeTruthy();
    });
});
