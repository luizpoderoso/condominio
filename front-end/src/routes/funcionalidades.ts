import { CalendarDays, CalendarPlus, ClipboardList, House, Link2, Megaphone, Package, Trees, Users, UserCog, Receipt, Wallet, type LucideIcon } from 'lucide-react';
import type { Perfil } from '@/services/identidade/tipos';

/**
 * Registro das funcionalidades do sistema. Ele alimenta:
 * - o menu lateral (só aparecem as do perfil ativo);
 * - os cartões da página inicial;
 * - a checagem de permissão de cada rota, em App.tsx.
 *
 * Para adicionar uma tela nova: crie a Tela<NomeDoCasoDeUso>.tsx em pages/<modulo>/, registre-a aqui
 * e adicione a <Route> correspondente em App.tsx.
 */
/** Grupos do menu lateral, na ordem em que aparecem (o menu e a página inicial seguem esta ordem). */
export const ORDEM_DOS_GRUPOS = ['IDENTIDADE', 'ESPAÇOS', 'COMUNICAÇÃO', 'FINANÇAS', 'PORTARIA'] as const;

export type GrupoDoMenu = (typeof ORDEM_DOS_GRUPOS)[number];

export interface Funcionalidade {
    caminho: string;
    titulo: string;
    descricao: string;
    icone: LucideIcon;
    /** Perfis que podem acessar. */
    perfis: Perfil[];
    /** Grupo do menu lateral, normalmente o módulo. */
    grupo: GrupoDoMenu;
}

export const FUNCIONALIDADES = {
    reservas: {
        caminho: '/reservas',
        titulo: 'Reservas',
        descricao: 'Consulte e cancele reservas de espaços de lazer.',
        icone: CalendarDays,
        perfis: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'ESPAÇOS',
    },
    solicitarReserva: {
        caminho: '/reservas/nova',
        titulo: 'Solicitar reserva',
        descricao: 'Reserve um espaço de lazer para a sua unidade.',
        icone: CalendarPlus,
        perfis: ['MORADOR'],
        grupo: 'ESPAÇOS',
    },
    espacos: {
        caminho: '/espacos-de-lazer',
        titulo: 'Espaços de lazer',
        descricao: 'Consulte os espaços, seus turnos e a disponibilidade. Síndico e Administrador também cadastram, editam, inativam e reativam.',
        icone: Trees,
        perfis: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'ESPAÇOS',
    },
    unidades: {
        caminho: '/unidades',
        titulo: 'Unidades habitacionais',
        descricao: 'Consulte as unidades do condomínio. Síndico e Administrador também cadastram, inativam e reativam.',
        icone: House,
        perfis: ['PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'ESPAÇOS',
    },
    comunicados: {
        caminho: '/comunicados',
        titulo: 'Comunicados',
        descricao: 'Leia os avisos do condomínio. Síndico e Administrador também publicam e inativam.',
        icone: Megaphone,
        perfis: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'COMUNICAÇÃO',
    },
    chamados: {
        caminho: '/chamados',
        titulo: 'Chamados',
        descricao: 'Acompanhe os chamados de manutenção. A equipe também atualiza o status.',
        icone: ClipboardList,
        perfis: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'COMUNICAÇÃO',
    },
    visitantes: {
        caminho: '/visitantes',
        titulo: 'Visitantes',
        descricao: 'Registre os visitantes do condomínio, consulte os ativos e inative cadastros.',
        icone: Users,
        perfis: ['PORTEIRO', 'ADMINISTRADOR'],
        grupo: 'PORTARIA',
    },
    encomendas: {
        caminho: '/encomendas',
        titulo: 'Encomendas',
        descricao: 'Acompanhe as encomendas recebidas na portaria. Porteiro e Administrador também registram, entregam e cancelam.',
        icone: Package,
        perfis: ['MORADOR', 'PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'PORTARIA',
    },
    usuarios: {
        caminho: '/usuarios',
        titulo: 'Usuários',
        descricao: 'Consulte os usuários do sistema. O Administrador também inativa contas.',
        icone: UserCog,
        perfis: ['PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'IDENTIDADE',
    },
    vinculos: {
        caminho: '/vinculos',
        titulo: 'Vínculos habitacionais',
        descricao: 'Vincule os moradores às suas unidades habitacionais.',
        icone: Link2,
        perfis: ['PORTEIRO', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'IDENTIDADE',
    },
    despesas: {
        caminho: '/despesas',
        titulo: 'Despesas',
        descricao: 'Consulte as despesas do condomínio. O Administrador também registra, atualiza e inativa.',
        icone: Receipt,
        perfis: ['SINDICO', 'ADMINISTRADOR'],
        grupo: 'FINANÇAS',
    },
    cobrancas: {
        caminho: '/cobrancas',
        titulo: 'Cobranças',
        descricao: 'Consulte as cobranças do condomínio. O Administrador também emite as cobranças do mês.',
        icone: Wallet,
        perfis: ['MORADOR', 'SINDICO', 'ADMINISTRADOR'],
        grupo: 'FINANÇAS',
    },
} satisfies Record<string, Funcionalidade>;

/**
 * Telas comuns a todos os perfis que ficam fora do registro acima
 * (não aparecem no menu de funcionalidades nem nos cartões da página inicial).
 */
export const CAMINHO_MINHA_CONTA = '/minha-conta';

/**
 * Funcionalidades que o perfil pode acessar, ordenadas pelo grupo (ORDEM_DOS_GRUPOS).
 * Dentro de cada grupo, vale a ordem do registro.
 */
export function funcionalidadesDoPerfil(perfil: Perfil | null): Funcionalidade[] {
    if (!perfil) return [];
    const posicao = (funcionalidade: Funcionalidade) => ORDEM_DOS_GRUPOS.indexOf(funcionalidade.grupo);
    return Object.values(FUNCIONALIDADES)
        .filter((funcionalidade: Funcionalidade) => funcionalidade.perfis.includes(perfil))
        .sort((a, b) => posicao(a) - posicao(b));
}

/** Agrupa as funcionalidades pelo grupo do menu, mantendo a ordem recebida. Usado pelo menu lateral e pela página inicial. */
export function agruparFuncionalidades(funcionalidades: Funcionalidade[]): [GrupoDoMenu, Funcionalidade[]][] {
    const grupos = new Map<GrupoDoMenu, Funcionalidade[]>();
    funcionalidades.forEach((funcionalidade) =>
        grupos.set(funcionalidade.grupo, [...(grupos.get(funcionalidade.grupo) ?? []), funcionalidade]));
    return [...grupos.entries()];
}
