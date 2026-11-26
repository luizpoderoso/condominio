/** Instante ISO (UTC) do começo do dia local de uma data `AAAA-MM-DD`; vazio se não houver data. */
export function inicioDoDia(data: string): string {
    if (!data) return '';
    const [ano, mes, dia] = data.split('-').map(Number);
    return new Date(ano, mes - 1, dia, 0, 0, 0, 0).toISOString();
}

/** Instante ISO (UTC) do último milissegundo do dia local de uma data `AAAA-MM-DD`; vazio se não houver data. */
export function fimDoDia(data: string): string {
    if (!data) return '';
    const [ano, mes, dia] = data.split('-').map(Number);
    return new Date(ano, mes - 1, dia, 23, 59, 59, 999).toISOString();
}
