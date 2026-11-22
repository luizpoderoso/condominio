import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Cobranca } from '@/services/financas/tipos';
import { adiarProximaResposta, iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const cobranca = (
    id: string, unidade: string, valor: number, vencimento: string,
    status: Cobranca['status'] = 'PENDENTE', mes = '2026-11', pagamento: string | null = null,
): Cobranca => ({
    idCobranca: id, idUnidade: `unidade-${unidade}`, unidadeNome: unidade, unidadeBloco: 'A', idTransacao: null,
    valorBase: valor, dataVencimento: vencimento, mesReferencia: mes, status, dataPagamento: pagamento,
});

const pagina = (content: Cobranca[]): Pagina<Cobranca> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 10,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

async function abrirTela(perfil: 'MORADOR' | 'SINDICO' | 'ADMINISTRADOR') {
    iniciarSessaoDeTeste(perfil);
    renderizarApp('/cobrancas');
    return screen.findByRole('list', { name: 'Lista de cobranças' });
}

const urlsChamadas = () => fetchMock.mock.calls.map(([url]) => String(url));
const ultimaConsultaDaLista = () => {
    const url = urlsChamadas().filter((url) => url.startsWith('/api/cobrancas?')).pop()!;
    return new URLSearchParams(url.split('?')[1]);
};

beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(2026, 10, 11, 10, 0)); // 11/11/2026 às 10:00
    rotas = {
        'GET /api/cobrancas': {
            status: 200,
            corpo: pagina([
                cobranca('c1', '101', 333.33, '2026-11-25'),
                cobranca('c3', '204', 333.33, '2026-11-05'),
                cobranca('c2', '101', 300, '2026-10-25', 'PAGA', '2026-10', '2026-10-20'),
            ]),
        },
        'GET /api/espacos/unidades-vinculadas': {
            status: 200,
            corpo: [{ id: 'unidade-101', nome: '101', bloco: 'A' }, { id: 'unidade-204', nome: '204', bloco: 'B' }],
        },
        'GET /api/cobrancas/valor-base': {
            status: 200,
            corpo: { mesReferencia: '2026-11', totalDespesas: 1000, quantidadeUnidades: 3, valorBase: 333.33 },
        },
        'POST /api/cobrancas': {
            status: 201,
            corpo: [cobranca('n1', '101', 333.33, '2026-11-21'), cobranca('n2', '102', 333.33, '2026-11-21'), cobranca('n3', '103', 333.33, '2026-11-21')],
        },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.useRealTimers();
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Cobranças — morador', () => {
    it('lista as cobranças com valor, unidade, mês, vencimento e situação (paga, pendente ou vencida)', async () => {
        const lista = await abrirTela('MORADOR');

        const pendente = within(lista).getAllByText(/R\$\s*333,33/)[0].closest('li')!;
        expect(within(pendente).getByText('Unidade 101 · Bloco A')).toBeTruthy();
        expect(within(pendente).getByText('Vencimento: 25/11/2026')).toBeTruthy();
        expect(within(pendente).getByText('Pendente')).toBeTruthy();

        expect(within(lista).getByText('Vencida')).toBeTruthy();           // c3 venceu em 05/11
        const paga = within(lista).getByText(/R\$\s*300,00/).closest('li')!;
        expect(within(paga).getByText('Paga')).toBeTruthy();
        expect(within(paga).getByText('Paga em 20/10/2026')).toBeTruthy();
        expect(within(paga).getByText('outubro de 2026')).toBeTruthy();
    });

    it('não emite cobranças nem filtra por situação da unidade, mas filtra pelas próprias unidades', async () => {
        await abrirTela('MORADOR');

        expect(screen.queryByRole('button', { name: /Emitir cobranças/ })).toBeNull();
        expect(screen.queryByLabelText('Situação da unidade')).toBeNull();

        const filtroUnidade = await screen.findByLabelText('Unidade'); // aparece quando as unidades do morador carregam
        await agir(() => fireEvent.change(filtroUnidade, { target: { value: 'unidade-204' } }));
        expect(ultimaConsultaDaLista().get('idUnidade')).toBe('unidade-204');
    });

    it('envia o filtro de status e de mês à API', async () => {
        await abrirTela('MORADOR');

        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PENDENTE' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('Mês'), { target: { value: '2026-11' } }));

        const consulta = ultimaConsultaDaLista();
        expect(consulta.get('status')).toBe('PENDENTE');
        expect(consulta.get('mesReferencia')).toBe('2026-11');
    });

    it('não consulta a API com um mês de ano inválido (mais de 4 dígitos)', async () => {
        await abrirTela('MORADOR');
        const antes = urlsChamadas().length;

        await agir(() => fireEvent.change(screen.getByLabelText('Mês'), { target: { value: '11111-04' } }));

        expect(urlsChamadas().slice(antes).some((url) => url.includes('mesReferencia=11111'))).toBe(false);
    });

    it('mostra a mensagem da API quando a listagem falha', async () => {
        rotas['GET /api/cobrancas'] = { status: 404, corpo: { detail: 'Unidade habitacional não encontrada' } };
        iniciarSessaoDeTeste('MORADOR');
        renderizarApp('/cobrancas');

        expect(await screen.findByText('Unidade habitacional não encontrada')).toBeTruthy();
    });
});

describe('Cobranças — pagamento pelo morador (UC09)', () => {
    const pagamento = {
        idCobranca: 'c1', idTransacao: 'ORD1', valor: 333.33,
        linkPagamento: 'https://www.mercadopago.com.br/checkout/v1/redirect?order_id=ORD1', expiraEm: '2026-11-11T14:00:00-03:00',
    };

    beforeEach(() => {
        rotas['POST /api/cobrancas/c1/pagamento'] = { status: 200, corpo: pagamento };
    });

    const abrirPagamento = async () => {
        const lista = await abrirTela('MORADOR');
        const primeira = within(lista).getAllByRole('listitem')[0];
        await agir(() => fireEvent.click(within(primeira).getByRole('button', { name: 'Pagar' })));
        return screen.findByRole('dialog');
    };

    it('oferece "Pagar" só nas cobranças pendentes, e só ao morador', async () => {
        const lista = await abrirTela('MORADOR');

        expect(within(lista).getAllByRole('button', { name: 'Pagar' })).toHaveLength(2); // c1 e c3; c2 já está paga
    });

    it('não oferece "Pagar" ao síndico', async () => {
        const lista = await abrirTela('SINDICO');

        expect(within(lista).queryByRole('button', { name: 'Pagar' })).toBeNull();
    });

    it('abre o pagamento no gateway e oferece o link da página de pagamento', async () => {
        const dialogo = await abrirPagamento();

        const link = within(dialogo).getByRole('link', { name: /Ir para o pagamento/ }) as HTMLAnchorElement;
        expect(link.href).toBe('https://www.mercadopago.com.br/checkout/v1/redirect?order_id=ORD1');
        expect(link.target).toBe('_blank');
        expect(within(dialogo).getByText(/Válido até/)).toBeTruthy();
        expect(within(dialogo).getByText(/só passa a Paga quando o banco confirmar/)).toBeTruthy();
        expect(fetchMock.mock.calls.some(([url, init]) => url === '/api/cobrancas/c1/pagamento' && init?.method === 'POST')).toBe(true);
    });

    it('fecha o pagamento e avisa quando o gateway confirma e a listagem passa a trazer a cobrança como paga', async () => {
        await abrirPagamento();
        rotas['GET /api/cobrancas'] = {
            status: 200,
            corpo: pagina([cobranca('c1', '101', 333.33, '2026-11-25', 'PAGA', '2026-11', '2026-11-11')]),
        };

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Atualizar situação' })));

        expect(screen.queryByRole('dialog')).toBeNull();
        expect(await screen.findByText(/Pagamento de .*333,33.* confirmado/)).toBeTruthy();
    });

    it('mantém o pagamento aberto enquanto o gateway não confirma', async () => {
        await abrirPagamento();

        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Atualizar situação' })));

        expect(screen.getByRole('dialog')).toBeTruthy();
    });

    it('mostra a orientação de tentar mais tarde quando o gateway está indisponível', async () => {
        rotas['POST /api/cobrancas/c1/pagamento'] = {
            status: 503,
            corpo: { detail: 'O serviço de pagamentos está indisponível no momento. Tente novamente mais tarde.' },
        };
        const lista = await abrirTela('MORADOR');
        const primeira = within(lista).getAllByRole('listitem')[0];

        await agir(() => fireEvent.click(within(primeira).getByRole('button', { name: 'Pagar' })));

        expect(await screen.findByText(/Tente novamente mais tarde/)).toBeTruthy();
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('avisa e atualiza a listagem quando a cobrança já está paga', async () => {
        rotas['POST /api/cobrancas/c1/pagamento'] = { status: 409, corpo: { detail: 'Esta cobrança já está paga.' } };
        const lista = await abrirTela('MORADOR');
        const consultasAntes = urlsChamadas().filter((url) => url.startsWith('/api/cobrancas?')).length;
        const primeira = within(lista).getAllByRole('listitem')[0];

        await agir(() => fireEvent.click(within(primeira).getByRole('button', { name: 'Pagar' })));

        expect(await screen.findByText('Esta cobrança já está paga.')).toBeTruthy();
        expect(urlsChamadas().filter((url) => url.startsWith('/api/cobrancas?')).length).toBeGreaterThan(consultasAntes);
    });
});

describe('Cobranças — síndico', () => {
    it('consulta todas as cobranças, filtra por situação da unidade e não emite', async () => {
        await abrirTela('SINDICO');

        expect(screen.queryByRole('button', { name: /Emitir cobranças/ })).toBeNull();
        expect(screen.queryByLabelText('Unidade')).toBeNull();

        await agir(() => fireEvent.change(screen.getByLabelText('Situação da unidade'), { target: { value: 'INADIMPLENTE' } }));
        expect(ultimaConsultaDaLista().get('statusInadimplencia')).toBe('INADIMPLENTE');
    });
});

describe('Cobranças — administrador', () => {
    async function abrirEmissao() {
        await abrirTela('ADMINISTRADOR');
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Emitir cobranças/ })));
        return screen.findByRole('dialog');
    }

    it('mostra o cálculo da cota do mês antes de emitir', async () => {
        const dialogo = await abrirEmissao();

        const calculo = await within(dialogo).findByLabelText('Cálculo da cobrança');
        expect(within(calculo).getByText(/R\$\s*1\.000,00/)).toBeTruthy();
        expect(within(calculo).getByText('3')).toBeTruthy();
        expect(within(calculo).getByText(/R\$\s*333,33/)).toBeTruthy();
        expect(urlsChamadas().some((url) => url === '/api/cobrancas/valor-base?mesReferencia=2026-11')).toBe(true);
    });

    it('emite as cobranças com o mês e o vencimento escolhidos e avisa quantas foram emitidas', async () => {
        const dialogo = await abrirEmissao();
        await within(dialogo).findByLabelText('Cálculo da cobrança');

        expect((within(dialogo).getByLabelText('Data de vencimento') as HTMLInputElement).value).toBe('2026-11-21'); // hoje + 10 dias
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Emitir cobranças' })));

        expect(await screen.findByText('3 cobranças emitidas para novembro de 2026.')).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ mesReferencia: '2026-11', dataVencimento: '2026-11-21' });
        expect(screen.queryByRole('dialog')).toBeNull();
    });

    it('bloqueia a emissão e mostra o motivo quando o mês não tem despesas ativas', async () => {
        rotas['GET /api/cobrancas/valor-base'] = { status: 422, corpo: { detail: 'Não existem despesas ativas no mês de referência informado.' } };
        const dialogo = await abrirEmissao();

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Não existem despesas ativas no mês de referência informado.');
        expect((within(dialogo).getByRole('button', { name: 'Emitir cobranças' }) as HTMLButtonElement).disabled).toBe(true);
    });

    it('não deixa emitir com vencimento anterior a hoje', async () => {
        const dialogo = await abrirEmissao();
        await within(dialogo).findByLabelText('Cálculo da cobrança');

        await agir(() => fireEvent.change(within(dialogo).getByLabelText('Data de vencimento'), { target: { value: '2026-11-01' } }));

        expect((within(dialogo).getByRole('button', { name: 'Emitir cobranças' }) as HTMLButtonElement).disabled).toBe(true);
    });

    it('mostra a mensagem da API quando a emissão é recusada', async () => {
        rotas['POST /api/cobrancas'] = { status: 422, corpo: { detail: 'Já existe uma cobrança registrada para a unidade 101 neste mês de referência.' } };
        const dialogo = await abrirEmissao();
        await within(dialogo).findByLabelText('Cálculo da cobrança');

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Emitir cobranças' })));

        expect((await within(dialogo).findAllByRole('alert')).some((alerta) => /Já existe uma cobrança/.test(alerta.textContent ?? ''))).toBe(true);
    });
});

describe('Cobranças — baixa manual pelo administrador (RF42)', () => {
    beforeEach(() => {
        rotas['POST /api/cobrancas/c1/pagamento-manual'] = {
            status: 200,
            corpo: cobranca('c1', '101', 333.33, '2026-11-25', 'PAGA', '2026-11', '2026-11-11'),
        };
    });

    async function abrirBaixa() {
        const lista = await abrirTela('ADMINISTRADOR');
        const primeira = within(lista).getAllByRole('listitem')[0];
        await agir(() => fireEvent.click(within(primeira).getByRole('button', { name: 'Dar baixa' })));
        return screen.findByRole('dialog');
    }

    const postsDaBaixa = () => fetchMock.mock.calls.filter(([url, init]) => url === '/api/cobrancas/c1/pagamento-manual' && init?.method === 'POST');

    it('oferece "Dar baixa" só nas pendentes e só ao administrador', async () => {
        const lista = await abrirTela('ADMINISTRADOR');

        expect(within(lista).getAllByRole('button', { name: 'Dar baixa' })).toHaveLength(2); // c1 e c3; c2 já está paga
    });

    it.each(['MORADOR', 'SINDICO'] as const)('não oferece "Dar baixa" ao perfil %s', async (perfil) => {
        const lista = await abrirTela(perfil);

        expect(within(lista).queryByRole('button', { name: 'Dar baixa' })).toBeNull();
    });

    it('registra a baixa com a data de hoje por padrão, avisa e recarrega a listagem', async () => {
        const dialogo = await abrirBaixa();
        const consultasAntes = urlsChamadas().filter((u) => u.startsWith('/api/cobrancas?')).length;

        expect((within(dialogo).getByLabelText('Data do pagamento') as HTMLInputElement).value).toBe('2026-11-11');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar baixa' })));

        expect(await screen.findByText(/Baixa registrada: .*333,33.* · Unidade 101\./)).toBeTruthy();
        expect(JSON.parse(String(postsDaBaixa()[0][1]!.body))).toEqual({ dataPagamento: '2026-11-11' });
        expect(screen.queryByRole('dialog')).toBeNull();
        expect(urlsChamadas().filter((u) => u.startsWith('/api/cobrancas?')).length).toBeGreaterThan(consultasAntes);
    });

    it('envia a data escolhida', async () => {
        const dialogo = await abrirBaixa();

        await agir(() => fireEvent.change(within(dialogo).getByLabelText('Data do pagamento'), { target: { value: '2026-11-05' } }));
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar baixa' })));

        expect(JSON.parse(String(postsDaBaixa()[0][1]!.body))).toEqual({ dataPagamento: '2026-11-05' });
    });

    it.each([
        ['futura', '2026-11-12'],
        ['anterior ao mês de referência', '2026-10-31'],
        ['em branco', ''],
    ])('bloqueia a confirmação com data %s', async (_descricao, data) => {
        const dialogo = await abrirBaixa();

        await agir(() => fireEvent.change(within(dialogo).getByLabelText('Data do pagamento'), { target: { value: data } }));

        expect((within(dialogo).getByRole('button', { name: 'Confirmar baixa' }) as HTMLButtonElement).disabled).toBe(true);
        expect(postsDaBaixa()).toHaveLength(0);
    });

    it('aceita o primeiro dia do mês de referência e o dia de hoje', async () => {
        const dialogo = await abrirBaixa();

        for (const data of ['2026-11-01', '2026-11-11']) {
            await agir(() => fireEvent.change(within(dialogo).getByLabelText('Data do pagamento'), { target: { value: data } }));
            expect((within(dialogo).getByRole('button', { name: 'Confirmar baixa' }) as HTMLButtonElement).disabled).toBe(false);
        }
    });

    it('avisa e atualiza a listagem quando a cobrança já foi paga por outro meio', async () => {
        rotas['POST /api/cobrancas/c1/pagamento-manual'] = { status: 409, corpo: { detail: 'Esta cobrança já está paga' } };
        const dialogo = await abrirBaixa();
        const consultasAntes = urlsChamadas().filter((u) => u.startsWith('/api/cobrancas?')).length;

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar baixa' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Esta cobrança já está paga');
        expect(urlsChamadas().filter((u) => u.startsWith('/api/cobrancas?')).length).toBeGreaterThan(consultasAntes);
    });

    it('mostra a mensagem da API quando a data é recusada', async () => {
        rotas['POST /api/cobrancas/c1/pagamento-manual'] = { status: 422, corpo: { detail: 'A data de pagamento não pode ser futura' } };
        const dialogo = await abrirBaixa();

        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Confirmar baixa' })));

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('A data de pagamento não pode ser futura');
    });
});

describe('Cobranças — outros perfis', () => {
    it('bloqueia a rota para o porteiro sem consultar a API', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/cobrancas');

        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
        expect(screen.queryByRole('list', { name: 'Lista de cobranças' })).toBeNull();
        expect(fetchMock.mock.calls.some(([url]) => String(url).startsWith('/api/cobrancas'))).toBe(false);
    });
});

describe('Cobranças — respostas fora de ordem', () => {
    const paga = pagina([cobranca('c1', '101', 333.33, '2026-11-25', 'PAGA', '2026-11', '2026-11-11')]);
    const pendente = pagina([cobranca('c1', '101', 333.33, '2026-11-25')]);

    async function abrirPagamento() {
        rotas['POST /api/cobrancas/c1/pagamento'] = {
            status: 200,
            corpo: { idCobranca: 'c1', idTransacao: 'ORD1', valor: 333.33, linkPagamento: 'https://example.com/pagar', expiraEm: '2026-11-11T14:00:00-03:00' },
        };
        const lista = await abrirTela('MORADOR');
        await agir(() => fireEvent.click(within(lista).getAllByRole('button', { name: 'Pagar' })[0]));
        await screen.findByRole('dialog');
    }

    const atualizar = () => agir(() => fireEvent.click(screen.getByRole('button', { name: 'Atualizar situação' })));

    it.each([200, 500])('ignora a resposta %i de um filtro antigo', async (status) => {
        await abrirTela('SINDICO');

        const responderAntiga = adiarProximaResposta(fetchMock);
        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PENDENTE' } }));
        rotas['GET /api/cobrancas'] = { status: 200, corpo: pagina([cobranca('c8', '808', 80, '2026-11-25', 'PAGA')]) };
        await agir(() => fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PAGA' } }));
        await screen.findByText(/808/);

        await responderAntiga({ status, corpo: pendente });

        expect(screen.getByText(/808/)).toBeTruthy();
        expect(screen.queryByRole('alert')).toBeNull();
    });

    it('ignora uma reconsulta antiga que chega depois da confirmação do pagamento', async () => {
        await abrirPagamento();
        const responderAntiga = adiarProximaResposta(fetchMock);
        await atualizar();
        rotas['GET /api/cobrancas'] = { status: 200, corpo: paga };
        await atualizar();
        await screen.findByText(/Pagamento de .* confirmado/);

        await responderAntiga({ status: 200, corpo: pendente });

        expect(screen.queryByRole('button', { name: 'Pagar' })).toBeNull();
    });

    // Com a API mais lenta que o intervalo do polling sempre há uma consulta mais nova em andamento
    it('aceita a confirmação mesmo com outra reconsulta ainda em andamento', async () => {
        await abrirPagamento();
        const responderPrimeira = adiarProximaResposta(fetchMock);
        await atualizar();
        adiarProximaResposta(fetchMock);
        await atualizar();

        await responderPrimeira({ status: 200, corpo: paga });

        expect(await screen.findByText(/Pagamento de .* confirmado/)).toBeTruthy();
    });
});
