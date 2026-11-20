import { describe, expect, it } from 'vitest';
import { funcionalidadesDoPerfil, ORDEM_DOS_GRUPOS } from './funcionalidades';

/** Grupos na ordem em que aparecem, sem repetição. */
const gruposEmOrdem = (perfil: Parameters<typeof funcionalidadesDoPerfil>[0]) =>
    [...new Set(funcionalidadesDoPerfil(perfil).map((funcionalidade) => funcionalidade.grupo))];

describe('funcionalidadesDoPerfil', () => {
    it('o Administrador vê os grupos na ordem identidade, espaços, comunicação, finanças, portaria', () => {
        expect(gruposEmOrdem('ADMINISTRADOR')).toEqual(['IDENTIDADE', 'ESPAÇOS', 'COMUNICAÇÃO', 'FINANÇAS', 'PORTARIA']);
    });

    it.each(['MORADOR', 'PORTEIRO', 'SINDICO'] as const)('o %s vê os grupos que tem acesso na mesma ordem', (perfil) => {
        const grupos = gruposEmOrdem(perfil);
        expect(grupos).toEqual(ORDEM_DOS_GRUPOS.filter((grupo) => grupos.includes(grupo)));
    });

    it('dentro do grupo, mantém a ordem do registro', () => {
        const espacos = funcionalidadesDoPerfil('MORADOR').filter((funcionalidade) => funcionalidade.grupo === 'ESPAÇOS');
        expect(espacos.map((funcionalidade) => funcionalidade.titulo)).toEqual(['Reservas', 'Solicitar reserva', 'Espaços de lazer']);
    });

    it('sem perfil, não há funcionalidades', () => {
        expect(funcionalidadesDoPerfil(null)).toEqual([]);
    });
});
