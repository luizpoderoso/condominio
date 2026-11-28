import { act, fireEvent, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Reserva } from '@/services/espacos/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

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
        'GET /api/espacos-de-lazer/ativos': { status: 200, corpo: [{ id: 'salao', nome: 'Salão de Festas', capacidadeMaxima: 80 }] },
        'GET /api/unidades/vinculadas': {
            status: 200,
            corpo: [{ id: 'unidade-101', nome: '101', bloco: 'A' }, { id: 'unidade-204', nome: '204', bloco: 'B' }],
        },
        'GET /api/espacos-de-lazer/salao/turnos-disponiveis': { status: 200, corpo: [{ id: 'noite', horarioInicio: '19:00:00', horarioTermino: '23:00:00' }] },
        'POST /api/espacos-de-lazer/salao/reservas': { status: 201, corpo: reserva('nova', '101') },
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
        rotas['POST /api/espacos-de-lazer/salao/reservas'] = { status: 409 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');
        await preencher();

        expect((await screen.findByRole('alert')).textContent).toMatch(/já foi reservado/);
    });

    it('avisa quando não consegue carregar as unidades do morador', async () => {
        rotas['GET /api/unidades/vinculadas'] = { status: 500 };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');

        expect((await screen.findByRole('alert')).textContent).toMatch(/Erro interno/);
    });
});


describe('Solicitar reserva — respostas fora de ordem', () => {
    beforeEach(async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/reservas/nova');
        const salao = await screen.findByRole('button', { name: /Salão de Festas/ });
        await agir(() => fireEvent.click(salao));
    });

    it.each([200, 500])('ignora os turnos (resposta %i) de uma data antiga', async (status) => {
        const responderAntiga = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2026-11-12' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2026-11-13' } }));
        await screen.findByRole('button', { name: /19:00 – 23:00/ });

        await responderAntiga({ status, corpo: [{ id: 'manha', horarioInicio: '08:00:00', horarioTermino: '12:00:00' }] });

        expect(screen.getByRole('button', { name: /19:00 – 23:00/ })).toBeTruthy();
        expect(screen.queryByRole('alert')).toBeNull();
    });

    it('não deixa escolher os turnos da data anterior enquanto carrega os da nova', async () => {
        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2026-11-12' } }));
        await screen.findByRole('button', { name: /19:00 – 23:00/ });

        adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2026-11-13' } }));

        expect(screen.queryByRole('button', { name: /19:00 – 23:00/ })).toBeNull();
        expect(screen.getByText('Carregando turnos…')).toBeTruthy();
    });
});
