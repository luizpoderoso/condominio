import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';

/** Junta classes do Tailwind, resolvendo conflitos (ex.: "px-2" + "px-4" → "px-4"). */
export function cn(...inputs: ClassValue[]) {
    return twMerge(clsx(inputs));
}

/** Iniciais das duas primeiras palavras do nome (ex.: "Maria Souza" → "MS"). */
export function iniciais(nome: string): string {
    return nome.split(' ').filter(Boolean).slice(0, 2).map((palavra) => palavra[0]).join('').toUpperCase();
}

/** CPF com 11 dígitos → `000.000.000-00`; outros valores voltam como vieram. */
export function formatarCpf(cpf: string): string {
    const digitos = cpf.replace(/\D/g, '');
    return digitos.length === 11 ? digitos.replace(/(\d{3})(\d{3})(\d{3})(\d{2})/, '$1.$2.$3-$4') : cpf;
}
