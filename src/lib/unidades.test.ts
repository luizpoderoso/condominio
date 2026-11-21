import { describe, expect, it } from 'vitest';
import { filtrarUnidades, rotuloUnidade } from './unidades';

const criarUnidade = (nome: string, bloco: string) => ({ id: `${bloco}-${nome}`, nome, bloco });
const unidades = [criarUnidade('101', 'A'), criarUnidade('102', 'A'), criarUnidade('1010', 'A'), criarUnidade('101', 'B'), criarUnidade('201', 'B'), criarUnidade('101', 'Ária')];
const rotulos = (busca: string) => filtrarUnidades(unidades, busca).map(rotuloUnidade);

describe('filtrarUnidades', () => {
    it('pelo número, traz a unidade em todos os blocos', () => {
        expect(rotulos('101')).toEqual([
            '101 – Bloco A', '101 – Bloco Ária', '101 – Bloco B', '1010 – Bloco A',
        ]);
    });

    it.each(['a 101', '101 a', 'bloco A 101', '101/A', '101-a', '101a', 'apto 101 bl a'])(
        'número e bloco juntos ("%s") trazem a unidade certa em primeiro e deixam de fora os outros blocos',
        (busca) => {
            const encontradas = rotulos(busca);
            expect(encontradas[0]).toBe('101 – Bloco A');
            expect(encontradas).not.toContain('101 – Bloco B');
        },
    );

    it('ignora maiúsculas e acentos', () => {
        expect(rotulos('ARIA 101')).toEqual(['101 – Bloco Ária']);
    });

    it('mostra primeiro o que bate exatamente, depois o que começa com o termo, depois o que só contém', () => {
        expect(rotulos('10').slice(0, 2)).toEqual(['101 – Bloco A', '102 – Bloco A']);
        expect(rotulos('01').at(-1)).toBe('201 – Bloco B');
    });

    it('pelo bloco, traz as unidades do bloco em ordem numérica', () => {
        expect(rotulos('bloco b')).toEqual(['101 – Bloco B', '201 – Bloco B']);
    });

    it('sem correspondência, devolve lista vazia', () => {
        expect(rotulos('999')).toEqual([]);
    });

    it('busca vazia devolve todas', () => {
        expect(rotulos('')).toHaveLength(unidades.length);
    });
});
