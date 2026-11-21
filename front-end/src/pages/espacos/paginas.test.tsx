import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Reserva } from '@/services/espacos/tipos';
import { iniciarSessaoDeTeste, paginaDeTeste, renderizarApp, simularApi } from '@/test/utils';

const reserva = (id: string, unidade: string, status: Reserva['status'] = 'ATIVA'): Reserva => ({
    idReserva: id, idEspaco: 'salao', espacoNome: 'Salão de Festas', dataReserva: '2026-11-13',
    horarioInicio: '19:00:00', horarioTermino: '23:00:00',
    idUnidade: `unidade-${unidade}`, unidadeNome: unidade, unidadeBloco: 'A', status,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 10, 11, 10, 0)); // 11/11/2026 às 10:00
    rotas = {
        'GET /api/espacos': { status: 200, corpo: [{ id: 'salao', nome: 'Salão de Festas', capacidadeMaxima: 80 }] },
        'GET /api/espacos/unidades-vinculadas': {
            status: 200,
            corpo: [{ id: 'unidade-101', nome: '101', bloco: 'A' }, { id: 'unidade-204', nome: '204', bloco: 'B' }],
        },
        'GET /api/espacos/salao/turnos-disponiveis': { status: 200, corpo: [{ id: 'noite', horarioInicio: '19:00:00', horarioTermino: '23:00:00' }] },
        'POST /api/espacos/salao/reservas': { status: 201, corpo: reserva('nova', '101') },
        'GET /api/espacos/reservas': { status: 200, corpo: paginaDeTeste([reserva('r2', '101', 'CANCELADA'), reserva('r1', '101')]) },
        'GET /api/espacos/unidades/opcoes': {
            status: 200,
            corpo: [
                { id: 'unidade-101', nome: '101', bloco: 'A', statusAtividade: 'ATIVO', statusInadimplencia: 'ADIMPLENTE' },
                { id: 'unidade-305', nome: '305', bloco: 'C', statusAtividade: 'INATIVO', statusInadimplencia: 'ADIMPLENTE' },
            ],
        },
        'PATCH /api/espacos/reservas/r1/cancelar': { status: 200, corpo: reserva('r1', '101', 'CANCELADA') },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Solicitar reserva', () => {
    async function preencher() {
        const salao = await screen.findByRole('button', { name: /Salão de Festas/ });
        await agir(() => fireEvent.click(salao));
        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2026-11-13' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /19:00 – 23:00/ })));
        await agir(() => fireEvent.change(screen.getByLabelText('Unidade habitacional'), { target: { value: 'unidade-101' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar reserva/ })));
    }

    it('envia a reserva à API e exibe o comprovante', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');
        await preencher();

        expect(await screen.findByText('Reserva confirmada')).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ data: '2026-11-13', idTurno: 'noite', idUnidade: 'unidade-101' });
    });

    it('mostra a mensagem da API quando a reserva é recusada', async () => {
        rotas['POST /api/espacos/salao/reservas'] = { status: 409 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');
        await preencher();

        expect((await screen.findByRole('alert')).textContent).toMatch(/já foi reservado/);
    });

    it('avisa quando não consegue carregar as unidades do morador', async () => {
        rotas['GET /api/espacos/unidades-vinculadas'] = { status: 500 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');

        expect((await screen.findByRole('alert')).textContent).toMatch(/Erro interno/);
    });
});

describe('Gerenciar reservas', () => {
    it('lista as reservas da API e cancela uma delas', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas');
        const lista = await screen.findByRole('list', { name: 'Lista de reservas' });
        await within(lista).findAllByText('Salão de Festas');
        expect(within(lista).getAllByRole('listitem')).toHaveLength(2);

        // Depois do cancelamento, a API devolve as duas reservas canceladas
        rotas['GET /api/espacos/reservas'] = { status: 200, corpo: paginaDeTeste([reserva('r2', '101', 'CANCELADA'), reserva('r1', '101', 'CANCELADA')]) };
        await agir(() => fireEvent.click(within(lista).getByRole('button', { name: /Cancelar/ })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar cancelamento/ })));

        expect(await screen.findByText(/Reserva cancelada/)).toBeTruthy();
        expect(within(lista).getAllByText('Cancelada')).toHaveLength(2);
    });

    it('morador filtra pelas suas unidades; os demais perfis, por todas as unidades do condomínio', async () => {
        iniciarSessaoDeTeste('MORADOR');
        const { unmount } = renderizarApp('/reservas');
        const filtroDoMorador = await screen.findByLabelText('Unidade');
        await within(filtroDoMorador).findByText('204 – Bloco B');
        expect(fetchMock.mock.calls.some(([url]) => String(url).includes('/unidades/opcoes'))).toBe(false);
        unmount();

        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/reservas');
        const filtroDoPorteiro = await screen.findByLabelText('Unidade');
        expect(await within(filtroDoPorteiro).findByText('305 – Bloco C')).toBeTruthy();
    });

    it('mostra o erro da API dentro do diálogo de cancelamento', async () => {
        rotas['PATCH /api/espacos/reservas/r1/cancelar'] = { status: 422, corpo: { detail: 'O prazo para cancelamento expirou.' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/reservas');
        const lista = await screen.findByRole('list', { name: 'Lista de reservas' });
        await within(lista).findAllByText('Salão de Festas');

        await agir(() => fireEvent.click(within(lista).getByRole('button', { name: /Cancelar/ })));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar cancelamento/ })));

        expect((await screen.findByRole('alert')).textContent).toBe('O prazo para cancelamento expirou.');
    });
});
