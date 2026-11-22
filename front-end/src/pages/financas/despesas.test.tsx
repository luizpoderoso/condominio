import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Despesa } from '@/services/financas/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const despesa = (id: string, detalhes: string, valor: number, status: Despesa['status'] = 'ATIVA'): Despesa => ({
    id, detalhes, valor, mesReferencia: '2026-11', status,
});

const pagina = (content: Despesa[]): Pagina<Despesa> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 10,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

/** Abre a tela de despesas já com a lista carregada. */
async function abrirTela(perfil: 'SINDICO' | 'ADMINISTRADOR') {
    iniciarSessaoDeTeste(perfil);
    renderizarApp('/despesas');
    return screen.findByRole('list', { name: 'Lista de despesas' });
}

const urlsChamadas = () => fetchMock.mock.calls.map(([url]) => String(url));

beforeEach(() => {
    rotas = {
        'GET /api/despesas': {
            status: 200,
            corpo: pagina([
                despesa('d1', 'Conta de energia das áreas comuns', 1500),
                despesa('d2', 'Manutenção do portão', 320.5, 'INATIVA'),
            ]),
        },
        'POST /api/despesas': { status: 201, corpo: despesa('d3', 'Limpeza da caixa d’água', 1500.5) },
        'PUT /api/despesas/d1': { status: 200, corpo: despesa('d1', 'Conta de energia das áreas comuns', 1800) },
        'POST /api/despesas/d1/inativar': { status: 200, corpo: despesa('d1', 'Conta de energia das áreas comuns', 1500, 'INATIVA') },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Despesas — síndico', () => {
    it('lista as despesas com valor, mês, status e detalhes completos, sem ações de alteração', async () => {
        const lista = await abrirTela('SINDICO');

        expect(within(lista).getByText(/R\$\s*1\.500,00/)).toBeTruthy();
        expect(within(lista).getByText('Conta de energia das áreas comuns')).toBeTruthy();
        expect(within(lista).getByText(/R\$\s*320,50/)).toBeTruthy();
        expect(within(lista).getAllByText('novembro de 2026')).toHaveLength(2);
        expect(within(lista).getByText('Ativa')).toBeTruthy();
        expect(within(lista).getByText('Inativa')).toBeTruthy();

        expect(screen.queryByRole('button', { name: /Nova despesa/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Editar/ })).toBeNull();
        expect(screen.queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('envia o filtro de status e de mês à API', async () => {
        await abrirTela('SINDICO');

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'ATIVA' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Mês'), { target: { value: '2026-11' } }));

        const ultima = urlsChamadas().filter((url) => url.startsWith('/api/despesas?')).pop()!;
        const consulta = new URLSearchParams(ultima.split('?')[1]);
        expect(consulta.get('status')).toBe('ATIVA');
        expect(consulta.get('mes')).toBe('2026-11');
        expect(consulta.get('page')).toBe('0');
    });

    it('não envia à API um mês com ano de 5 dígitos', async () => {
        await abrirTela('SINDICO');
        const antes = urlsChamadas().length;

        await agir(() => fireEvent.change(screen.getByLabelText('Mês'), { target: { value: '11111-04' } }));

        const novas = urlsChamadas().slice(antes).filter((url) => url.startsWith('/api/despesas?'));
        for (const url of novas) expect(new URLSearchParams(url.split('?')[1]).get('mes')).toBeFalsy();
        expect(screen.getByText(/Informe um ano entre/)).toBeTruthy();
    });

    it('mostra a mensagem da API quando a listagem falha', async () => {
        rotas['GET /api/despesas'] = { status: 403, corpo: { detail: 'Acesso negado' } };
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/despesas');

        expect(await screen.findByText('Acesso negado')).toBeTruthy();
    });
});

describe('Despesas — administrador', () => {
    it('só oferece editar e inativar para despesa ativa', async () => {
        const lista = await abrirTela('ADMINISTRADOR');

        const ativa = within(lista).getByText('Conta de energia das áreas comuns').closest('li')!;
        const inativa = within(lista).getByText('Manutenção do portão').closest('li')!;
        expect(within(ativa).getByRole('button', { name: /Editar/ })).toBeTruthy();
        expect(within(ativa).getByRole('button', { name: /Inativar/ })).toBeTruthy();
        expect(within(inativa).queryByRole('button', { name: /Editar/ })).toBeNull();
        expect(within(inativa).queryByRole('button', { name: /Inativar/ })).toBeNull();
    });

    it('registra uma despesa e avisa que foi registrada', async () => {
        await abrirTela('ADMINISTRADOR');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova despesa/ })));
        const dialogo = await screen.findByRole('dialog');

        await agir(() => {
            fireEvent.change(within(dialogo).getByLabelText('Detalhes da despesa'), { target: { value: '  Limpeza da caixa d’água  ' } });
            fireEvent.change(within(dialogo).getByLabelText('Valor (R$)'), { target: { value: '1500.50' } });
            fireEvent.change(within(dialogo).getByLabelText('Mês de referência'), { target: { value: '2026-11' } });
        });
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Registrar despesa' })));

        expect(await screen.findByText('Despesa registrada.')).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ detalhes: 'Limpeza da caixa d’água', valor: 1500.5, mesReferencia: '2026-11' });
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('não deixa registrar com mês de ano com 5 dígitos', async () => {
        await abrirTela('ADMINISTRADOR');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova despesa/ })));
        const dialogo = await screen.findByRole('dialog');

        await agir(() => {
            fireEvent.change(within(dialogo).getByLabelText('Detalhes da despesa'), { target: { value: 'Conta de água' } });
            fireEvent.change(within(dialogo).getByLabelText('Valor (R$)'), { target: { value: '100' } });
            fireEvent.change(within(dialogo).getByLabelText('Mês de referência'), { target: { value: '11111-04' } });
        });
        expect((within(dialogo).getByRole('button', { name: 'Registrar despesa' }) as HTMLButtonElement).disabled).toBe(true);
    });

    it('mostra placeholders nos campos de detalhes e valor', async () => {
        await abrirTela('ADMINISTRADOR');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova despesa/ })));
        const dialogo = await screen.findByRole('dialog');

        expect(within(dialogo).getByLabelText('Detalhes da despesa').getAttribute('placeholder')).toBeTruthy();
        expect(within(dialogo).getByLabelText('Valor (R$)').getAttribute('placeholder')).toBeTruthy();
    });

    it('não deixa registrar com valor zero ou campos vazios', async () => {
        await abrirTela('ADMINISTRADOR');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Nova despesa/ })));
        const dialogo = await screen.findByRole('dialog');
        const registrar = within(dialogo).getByRole('button', { name: 'Registrar despesa' }) as HTMLButtonElement;

        expect(registrar.disabled).toBe(true);
        await agir(() => {
            fireEvent.change(within(dialogo).getByLabelText('Detalhes da despesa'), { target: { value: 'Conta de água' } });
            fireEvent.change(within(dialogo).getByLabelText('Valor (R$)'), { target: { value: '0' } });
        });
        expect(registrar.disabled).toBe(true);
    });

    it('edita a despesa com os dados atuais preenchidos e envia o PUT', async () => {
        const lista = await abrirTela('ADMINISTRADOR');
        const ativa = within(lista).getByText('Conta de energia das áreas comuns').closest('li')!;
        await agir(() => fireEvent.click(within(ativa).getByRole('button', { name: /Editar/ })));
        const dialogo = await screen.findByRole('dialog');

        expect((within(dialogo).getByLabelText('Valor (R$)') as HTMLInputElement).value).toBe('1500');
        expect((within(dialogo).getByLabelText('Mês de referência') as HTMLInputElement).value).toBe('2026-11');
        await agir(() => fireEvent.change(within(dialogo).getByLabelText('Valor (R$)'), { target: { value: '1800' } }));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Salvar alterações' })));

        expect(await screen.findByText('Despesa atualizada.')).toBeTruthy();
        const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')!;
        expect(JSON.parse(String(put[1]!.body))).toEqual({ detalhes: 'Conta de energia das áreas comuns', valor: 1800, mesReferencia: '2026-11' });
    });

    it('mostra a mensagem da API quando a atualização é recusada', async () => {
        rotas['PUT /api/despesas/d1'] = { status: 422, corpo: { detail: 'Não é possível alterar uma despesa inativa' } };
        const lista = await abrirTela('ADMINISTRADOR');
        const ativa = within(lista).getByText('Conta de energia das áreas comuns').closest('li')!;
        await agir(() => fireEvent.click(within(ativa).getByRole('button', { name: /Editar/ })));
        const dialogo = await screen.findByRole('dialog');

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Salvar alterações' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Não é possível alterar uma despesa inativa');
    });

    it('pede confirmação antes de inativar e depois avisa que foi inativada', async () => {
        const lista = await abrirTela('ADMINISTRADOR');
        const ativa = within(lista).getByText('Conta de energia das áreas comuns').closest('li')!;
        await agir(() => fireEvent.click(within(ativa).getByRole('button', { name: /Inativar/ })));
        const dialogo = await screen.findByRole('dialog');

        expect(fetchMock.mock.calls.some(([url, init]) => String(url).includes('/inativar') && init?.method === 'POST')).toBe(false);
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect(await screen.findByText(/Despesa inativada/)).toBeTruthy();
        expect(fetchMock.mock.calls.some(([url, init]) => String(url) === '/api/despesas/d1/inativar' && init?.method === 'POST')).toBe(true);
    });

    it('mostra a mensagem da API quando a despesa já estava inativa', async () => {
        rotas['POST /api/despesas/d1/inativar'] = { status: 409, corpo: { detail: 'A despesa já está inativa' } };
        const lista = await abrirTela('ADMINISTRADOR');
        const ativa = within(lista).getByText('Conta de energia das áreas comuns').closest('li')!;
        await agir(() => fireEvent.click(within(ativa).getByRole('button', { name: /Inativar/ })));
        const dialogo = await screen.findByRole('dialog');

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Confirmar inativação/ })));

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('A despesa já está inativa');
    });
});

describe('Despesas — outros perfis', () => {
    it('bloqueia a rota para morador sem consultar a API', async () => {
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/despesas');

        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
        expect(screen.queryByRole('list', { name: 'Lista de despesas' })).toBeNull();
        expect(fetchMock.mock.calls.some(([url]) => String(url).startsWith('/api/despesas'))).toBe(false);
    });
});

describe('Despesas — respostas fora de ordem', () => {
    it.each([200, 500])('ignora a resposta %i de um filtro antigo', async (status) => {
        await abrirTela('SINDICO');

        const responderAntiga = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'ATIVA' } }));
        rotas['GET /api/despesas'] = { status: 200, corpo: pagina([despesa('d8', 'Resultado atual', 80, 'INATIVA')]) };
        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'INATIVA' } }));
        await screen.findByText('Resultado atual');

        await responderAntiga({ status, corpo: pagina([despesa('d9', 'Resultado antigo', 90)]) });

        expect(screen.getByText('Resultado atual')).toBeTruthy();
        expect(screen.queryByRole('alert')).toBeNull();
    });
});
