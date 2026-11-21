import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { EspacoDeLazerDetalhe } from '@/services/espacos/tipos';
import { iniciarSessaoDeTeste, paginaDeTeste, renderizarApp, simularApi } from '@/test/utils';

const BASE = '/api/espacos/espacos-de-lazer';

const salao: EspacoDeLazerDetalhe = {
    id: 'e1', nome: 'Salão de Festas', capacidadeMaxima: 80, status: 'ATIVO',
    turnos: [
        { id: 't1', horarioInicio: '08:00:00', horarioTermino: '12:00:00' },
        { id: 't2', horarioInicio: '14:00:00', horarioTermino: '18:00:00' },
    ],
};
const quadra: EspacoDeLazerDetalhe = {
    id: 'e2', nome: 'Quadra', capacidadeMaxima: 20, status: 'INATIVO',
    turnos: [{ id: 't3', horarioInicio: '09:00:00', horarioTermino: '10:00:00' }],
};

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

const lista = () => screen.findByRole('list', { name: 'Lista de espaços de lazer' });

/** Corpo JSON da última requisição feita com o método informado. */
const corpoEnviado = (metodo: string) =>
    JSON.parse(String(fetchMock.mock.calls.filter(([, init]) => init?.method === metodo).at(-1)![1]!.body));

beforeEach(() => {
    rotas = {
        [`GET ${BASE}`]: { status: 200, corpo: paginaDeTeste([quadra, salao]) },
        [`GET ${BASE}/e1/disponibilidade`]: {
            status: 200,
            corpo: [{ ...salao.turnos[0], disponivel: false }, { ...salao.turnos[1], disponivel: true }],
        },
        [`POST ${BASE}`]: { status: 201, corpo: { ...salao, id: 'e3', nome: 'Piscina' } },
        [`PUT ${BASE}/e1`]: { status: 200, corpo: { ...salao, nome: 'Salão Principal' } },
        [`POST ${BASE}/e1/inativacao`]: { status: 200, corpo: { ...salao, status: 'INATIVO' } },
        [`POST ${BASE}/e2/ativacao`]: { status: 200, corpo: { ...quadra, status: 'ATIVO' } },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Visualizar Espaços de Lazer', () => {
    it('morador consulta espaços ativos e inativos com os turnos, sem ações de gestão', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/espacos-de-lazer');

        const itens = within(await lista()).getAllByRole('listitem').filter((item) => item.parentElement?.getAttribute('aria-label') === 'Lista de espaços de lazer');
        expect(itens).toHaveLength(2);
        expect(within(itens[0]).getByText('Quadra')).toBeTruthy();
        expect(within(itens[0]).getByText('Inativo')).toBeTruthy();
        expect(within(itens[1]).getByText('Até 80 pessoas')).toBeTruthy();
        expect(within(itens[1]).getByText('08:00 – 12:00')).toBeTruthy();
        expect(within(itens[1]).getByText('14:00 – 18:00')).toBeTruthy();
        expect(screen.queryByRole('button', { name: /Novo espaço/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Editar|Inativar|Reativar/ })).toBeNull();
    });

    it('mostra a disponibilidade dos turnos na data escolhida', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Ver disponibilidade de Salão de Festas' })));
        const turnos = await within(screen.getByRole('dialog')).findAllByRole('listitem');
        expect(within(turnos[0]).getByText('Ocupado')).toBeTruthy();
        expect(within(turnos[1]).getByText('Livre')).toBeTruthy();

        await agir(() => fireEvent.change(screen.getByLabelText('Data'), { target: { value: '2030-01-15' } }));
        expect(String(fetchMock.mock.calls.at(-1)![0])).toContain('/e1/disponibilidade?data=2030-01-15');
    });

    it('envia os filtros de busca e status na consulta', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'ATIVO' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Nome do espaço'), { target: { value: ' Salão ' } }));

        const ultimaUrl = String(fetchMock.mock.calls.at(-1)![0]);
        expect(ultimaUrl).toContain('status=ATIVO');
        expect(ultimaUrl).toContain('busca=Sal');
    });

    it('informa quando nenhum espaço é encontrado', async () => {
        rotas[`GET ${BASE}`] = { status: 200, corpo: paginaDeTeste([]) };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/espacos-de-lazer');

        expect(await screen.findByText('Nenhum espaço de lazer encontrado.')).toBeTruthy();
    });
});

describe('Manter Espaços de Lazer', () => {
    async function abrirCadastro() {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/espacos-de-lazer');
        await lista();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Novo espaço/ })));
        return screen.findByRole('dialog');
    }

    it('cadastra um espaço com dois turnos e recarrega a lista', async () => {
        const dialogo = await abrirCadastro();
        const cadastrar = within(dialogo).getByRole('button', { name: 'Cadastrar' }) as HTMLButtonElement;
        expect(cadastrar.disabled).toBe(true);

        fireEvent.change(within(dialogo).getByLabelText('Nome do espaço'), { target: { value: ' Piscina ' } });
        fireEvent.change(within(dialogo).getByLabelText('Capacidade máxima (pessoas)'), { target: { value: '30' } });
        fireEvent.change(within(dialogo).getByLabelText('Início do turno 1'), { target: { value: '08:00' } });
        fireEvent.change(within(dialogo).getByLabelText('Término do turno 1'), { target: { value: '12:00' } });
        fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar turno/ }));
        fireEvent.change(within(dialogo).getByLabelText('Início do turno 2'), { target: { value: '13:00' } });
        fireEvent.change(within(dialogo).getByLabelText('Término do turno 2'), { target: { value: '17:00' } });
        await agir(() => fireEvent.click(cadastrar));

        expect(corpoEnviado('POST')).toEqual({
            nome: 'Piscina',
            capacidadeMaxima: 30,
            turnos: [
                { horarioInicio: '08:00', horarioTermino: '12:00' },
                { horarioInicio: '13:00', horarioTermino: '17:00' },
            ],
        });
        expect(await screen.findByText('Espaço Piscina cadastrado.')).toBeTruthy();
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('limita o nome a 50 caracteres e exige ao menos um turno', async () => {
        const dialogo = await abrirCadastro();
        expect(within(dialogo).getByLabelText('Nome do espaço').getAttribute('maxLength')).toBe('50');
        expect((within(dialogo).getByRole('button', { name: 'Remover turno 1' }) as HTMLButtonElement).disabled).toBe(true);
    });

    it('mostra no diálogo o erro de turnos sobrepostos', async () => {
        rotas[`POST ${BASE}`] = { status: 422, corpo: { detail: 'Os turnos das 08:00 às 12:00 e das 11:00 às 13:00 se sobrepõem' } };
        const dialogo = await abrirCadastro();

        fireEvent.change(within(dialogo).getByLabelText('Nome do espaço'), { target: { value: 'Piscina' } });
        fireEvent.change(within(dialogo).getByLabelText('Capacidade máxima (pessoas)'), { target: { value: '30' } });
        fireEvent.change(within(dialogo).getByLabelText('Início do turno 1'), { target: { value: '08:00' } });
        fireEvent.change(within(dialogo).getByLabelText('Término do turno 1'), { target: { value: '12:00' } });
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Cadastrar' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/se sobrepõem/);
    });

    it('edita o espaço mantendo os ids dos turnos existentes e removendo um turno', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Editar Salão de Festas' })));
        const dialogo = await screen.findByRole('dialog');
        expect((within(dialogo).getByLabelText('Início do turno 2') as HTMLInputElement).value).toBe('14:00');

        fireEvent.change(within(dialogo).getByLabelText('Nome do espaço'), { target: { value: 'Salão Principal' } });
        fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover turno 2' }));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Salvar alterações' })));

        expect(corpoEnviado('PUT')).toEqual({
            nome: 'Salão Principal',
            capacidadeMaxima: 80,
            turnos: [{ id: 't1', horarioInicio: '08:00', horarioTermino: '12:00' }],
        });
        expect(await screen.findByText('Espaço Salão Principal atualizado.')).toBeTruthy();
    });

    it('mostra no diálogo o conflito de turno com reservas', async () => {
        rotas[`PUT ${BASE}/e1`] = { status: 409, corpo: { detail: 'O turno das 14:00 às 18:00 possui reservas e não pode ser removido' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Editar Salão de Festas' })));
        const dialogo = await screen.findByRole('dialog');
        fireEvent.click(within(dialogo).getByRole('button', { name: 'Remover turno 2' }));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Salvar alterações' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/possui reservas e não pode ser removido/);
    });

    it('inativa um espaço ativo após confirmação', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar Salão de Festas' })));
        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText(/deixará de aceitar novas reservas/)).toBeTruthy();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect(fetchMock.mock.calls.some(([url]) => String(url).endsWith('/espacos-de-lazer/e1/inativacao'))).toBe(true);
        expect(await screen.findByText(/Espaço Salão de Festas inativado/)).toBeTruthy();
    });

    it('mostra no diálogo o bloqueio por reservas ativas ao inativar', async () => {
        rotas[`POST ${BASE}/e1/inativacao`] = {
            status: 409,
            corpo: { detail: 'O espaço de lazer possui reservas ativas a partir de hoje e não pode ser inativado' },
        };
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Inativar Salão de Festas' })));
        const dialogo = await screen.findByRole('dialog');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/possui reservas ativas/);
    });

    it('reativa um espaço inativo', async () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/espacos-de-lazer');
        await lista();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Reativar Quadra' })));
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: /Confirmar reativação/ })));

        expect(await screen.findByText('Espaço Quadra reativado.')).toBeTruthy();
    });
});
