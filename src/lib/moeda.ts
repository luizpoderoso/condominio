/** 1500.5 → "R$ 1.500,50". */
export function formatarMoeda(valor: number): string {
    return valor.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}
