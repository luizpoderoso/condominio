const doisDigitos = (n: number) => String(n).padStart(2, '0');

/** Data local no formato `AAAA-MM-DD` (sem UTC, para não "virar o dia" à noite). */
export function dataDeHoje(agora: Date = new Date()): string {
    return `${agora.getFullYear()}-${doisDigitos(agora.getMonth() + 1)}-${doisDigitos(agora.getDate())}`;
}

/** Soma (ou subtrai) dias de uma data `AAAA-MM-DD`. */
export function somarDias(data: string, dias: number): string {
    const [ano, mes, dia] = data.split('-').map(Number);
    return dataDeHoje(new Date(ano, mes - 1, dia + dias));
}

/** Data e hora local de um dia + horário (`HH:mm` ou `HH:mm:ss`). */
export function dataHora(data: string, horario: string): Date {
    const [ano, mes, dia] = data.split('-').map(Number);
    const [hora, minuto] = horario.split(':').map(Number);
    return new Date(ano, mes - 1, dia, hora, minuto);
}

/** `AAAA-MM-DD` → "qui., 12 de nov. de 2026". */
export function formatarData(data: string): string {
    const [ano, mes, dia] = data.split('-').map(Number);
    return new Date(ano, mes - 1, dia).toLocaleDateString('pt-BR', {
        weekday: 'short',
        day: '2-digit',
        month: 'short',
        year: 'numeric',
    });
}

/** `HH:mm:ss` → `HH:mm`. */
export function formatarHorario(horario: string): string {
    return horario.slice(0, 5);
}
