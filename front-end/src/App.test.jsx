import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from './App';

describe('App', () => {
    it('renderiza o título do sistema', () => {
        render(<App />);
        expect(screen.getByRole('heading', { name: /gestão de condomínio/i })).toBeTruthy();
    });
});
