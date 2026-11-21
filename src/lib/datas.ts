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

/** Instante ISO (ex.: `2026-11-10T15:00:00Z`) → "10/11/2026 12:00", no fuso do navegador. */
export function formatarDataHora(instante: string): string {
    return new Date(instante).toLocaleString('pt-BR', {
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
    });
}

/** Instante ISO → "22 de mar. de 2026", no fuso do navegador. */
export function formatarDataCurta(instante: string): string {
    return new Date(instante).toLocaleDateString('pt-BR', { day: 'numeric', month: 'short', year: 'numeric' });
}

/** Mês local no formato `AAAA-MM` (o mesmo valor de um `<input type="month">`). */
export function mesAtual(agora: Date = new Date()): string {
    return `${agora.getFullYear()}-${doisDigitos(agora.getMonth() + 1)}`;
}

/** `AAAA-MM` → "novembro de 2026". */
export function formatarMes(mes: string): string {
    const [ano, numero] = mes.split('-').map(Number);
    return new Date(ano, numero - 1, 1).toLocaleDateString('pt-BR', { month: 'long', year: 'numeric' });
}

/** Faixa de anos aceita nos campos de mês (evita anos de 5+ dígitos digitados por engano). */
export const ANO_MINIMO = 2000;
export const ANO_MAXIMO = 2100;
export const MES_MINIMO = `${ANO_MINIMO}-01`;
export const MES_MAXIMO = `${ANO_MAXIMO}-12`;
export const MES_VALIDO = /^\d{4}-(0[1-9]|1[0-2])$/;

/** `true` se for `AAAA-MM` com ano de 4 dígitos dentro da faixa aceita. */
export function mesValido(mes: string): boolean {
    const correspondencia = /^(\d{4})-(0[1-9]|1[0-2])$/.exec(mes);
    return correspondencia !== null && Number(correspondencia[1]) >= ANO_MINIMO && Number(correspondencia[1]) <= ANO_MAXIMO;
}

/** `AAAA-MM-DD` → "25/11/2026" (sem passar por UTC, para não "virar o dia"). */
export function formatarDataNumerica(data: string): string {
    const [ano, mes, dia] = data.split('-');
    return `${dia}/${mes}/${ano}`;
}
