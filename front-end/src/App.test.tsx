import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from './App';

describe('App', () => {
    it('abre na tela de login quando ninguém entrou', () => {
        render(<App />);
        expect(screen.getByText('Entre com seu e-mail, senha e perfil.')).toBeTruthy();
    });
});
