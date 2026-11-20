/** Mantém só os dígitos de um texto (o back-end guarda o CPF sem máscara, CHAR(11)). */
export function somenteDigitos(texto: string): string {
    return texto.replace(/\D/g, '');
}

/** Aplica a máscara `000.000.000-00` de forma progressiva, aceitando CPF incompleto (para digitação). */
export function formatarCpf(cpf: string): string {
    const digitos = somenteDigitos(cpf).slice(0, 11);
    return digitos
        .replace(/^(\d{3})(\d)/, '$1.$2')
        .replace(/^(\d{3})\.(\d{3})(\d)/, '$1.$2.$3')
        .replace(/^(\d{3})\.(\d{3})\.(\d{3})(\d)/, '$1.$2.$3-$4');
}

/** Mascara o CPF para exibição, mostrando só os dígitos do meio: `***.456.789-**`. */
export function mascararCpf(cpf: string): string {
    const digitos = somenteDigitos(cpf);
    if (digitos.length !== 11) return '***.***.***-**';
    return `***.${digitos.slice(3, 6)}.${digitos.slice(6, 9)}-**`;
}
