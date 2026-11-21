import { describe, expect, it } from 'vitest';
import { tokenQueExpiraEm } from '@/test/utils';
import { expiracaoDoToken, tokenExpirado } from './sessaoArmazenada';

describe('expiração do token', () => {
    it('lê o exp do JWT, já descontando a folga de 5 segundos', () => {
        const token = tokenQueExpiraEm(60_000);
        const exp = Math.floor((Date.now() + 60_000) / 1000) * 1000;
        expect(expiracaoDoToken(token)).toBe(exp - 5_000);
    });

    it('token válido não está expirado; token vencido está', () => {
        expect(tokenExpirado(tokenQueExpiraEm(60_000))).toBe(false);
        expect(tokenExpirado(tokenQueExpiraEm(-1_000))).toBe(true);
    });

    it('trata como expirado o token que vence dentro da folga', () => {
        expect(tokenExpirado(tokenQueExpiraEm(2_000))).toBe(true);
    });

    it('token ilegível não conta como expirado: o servidor decide', () => {
        expect(expiracaoDoToken('token-de-teste')).toBeNull();
        expect(tokenExpirado('token-de-teste')).toBe(false);
        expect(tokenExpirado(`header.${btoa(JSON.stringify({ sub: 'x' }))}.assinatura`)).toBe(false);
    });
});
