import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { formatarDataHora } from '@/lib/datas';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { UnidadeHabitacionalDetalhe } from '@/services/espacos/tipos';
import type { Visitante } from '@/services/portaria/tipos';
import type { Visita } from '@/services/portaria/visitasTipos';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const visitante = (id: string, nome: string, cpf: string): Visitante => ({ id, nome, cpf });
const visita = (id: string, nomeUnidade: string, blocoUnidade: string, dataEHoraVisita: string): Visita => ({
    id, nomeUnidade, blocoUnidade, dataEHoraVisita,
});
const unidade = (id: string, nome: string, bloco: string): UnidadeHabitacionalDetalhe => ({
    id, nome, bloco, statusAtividade: 'ATIVO', statusInadimplencia: 'ADIMPLENTE',
});
const pagina = <T,>(content: T[], extras: Partial<Pagina<T>> = {}): Pagina<T> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 5, ...extras,
});

const carlos = visitante('v1', 'Carlos Andrade', '12345678909');
const beatriz = visitante('v2', 'Beatriz Lima', '98765432100');
const recente = visita('vi1', '202', 'B', '2026-11-12T13:00:00Z');
const antiga = visita('vi2', '101', 'A', '2026-11-10T15:00:00Z');

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

/** Digita na busca de unidade e escolhe a sugestão. */
async function escolherUnidade(campo: HTMLElement, busca: string, rotulo: string) {
    await agir(() => fireEvent.change(campo, { target: { value: busca } }));
    await agir(() => fireEvent.click(screen.getByRole('option', { name: rotulo })));
}

/** Chamadas feitas à API para um método e caminho (sem os parâmetros da URL). */
const chamadas = (metodo: string, caminho: string) =>
    fetchMock.mock.calls.filter(([url, init]) => (init?.method ?? 'GET') === metodo && String(url).split('?')[0] === caminho);

/** Parâmetros da última consulta feita a um caminho. */
const ultimosParametros = (caminho: string) =>
    new URL(String(chamadas('GET', caminho).at(-1)![0]), 'http://localhost').searchParams;

async function abrirDetalhes(nome = 'Carlos Andrade') {
    const botao = await screen.findByRole('button', { name: `Detalhes do visitante ${nome}` });
    await agir(() => fireEvent.click(botao));
    return screen.findByRole('dialog');
}

beforeEach(() => {
    rotas = {
        'GET /api/visitantes': { status: 200, corpo: pagina([carlos, beatriz], { size: 12 }) },
        'POST /api/visitantes': { status: 201, corpo: visitante('v3', 'Daniela Rocha', '11122233344') },
        'POST /api/visitantes/v1/inativacao': { status: 200, corpo: visitante('v1', 'XXXXXXXXXXXX', '00000000000') },
        'GET /api/visitantes/v1/visitas': { status: 200, corpo: pagina([recente, antiga]) },
        'GET /api/visitantes/v2/visitas': { status: 200, corpo: pagina([visita('vi3', '303', 'C', '2026-11-11T10:00:00Z')]) },
        'GET /api/unidades/opcoes': { status: 200, corpo: [unidade('u1', '101', 'A'), unidade('u2', '202', 'B')] },
        'POST /api/visitas': { status: 201, corpo: visita('vi9', '101', 'A', '2026-11-15T12:00:00Z') },
    };
    fetchMock = simularApi(rotas);
});

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Visitantes — acesso', () => {
    it.each(['MORADOR', 'SINDICO'] as const)('%s não acessa a tela e a API não é consultada', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/visitantes');

        expect(await screen.findByText('Acesso não permitido')).toBeTruthy();
        expect(fetchMock).not.toHaveBeenCalled();
    });

    it('porteiro enxerga o item Visitantes no menu e na página inicial', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/');

        expect(await screen.findAllByRole('link', { name: /Visitantes/ })).not.toHaveLength(0);
    });
});

describe('Visitantes — listagem', () => {
    it.each(['PORTEIRO', 'ADMINISTRADOR'] as const)('%s vê os visitantes com o CPF formatado', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/visitantes');

        const lista = await screen.findByRole('list', { name: 'Lista de visitantes' });
        expect(within(lista).getAllByRole('listitem')).toHaveLength(2);
        expect(within(lista).getByText('Carlos Andrade')).toBeTruthy();
        expect(within(lista).getByText('***.456.789-**')).toBeTruthy();
        expect(String(fetchMock.mock.calls[0][0])).toContain('page=0');
    });

    it('filtra por nome enviando o termo à API', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await screen.findByRole('list', { name: 'Lista de visitantes' });

        await agir(() => fireEvent.change(screen.getByLabelText('Nome do visitante'), { target: { value: ' Carlos ' } }));

        expect(fetchMock.mock.calls.some(([url]) => String(url).includes('nome=Carlos'))).toBe(true);
    });

    it('avisa quando não há visitantes', async () => {
        rotas['GET /api/visitantes'] = { status: 200, corpo: pagina([]) };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');

        expect(await screen.findByText('Nenhum visitante encontrado.')).toBeTruthy();
    });

    it('mostra o erro da API quando a listagem falha', async () => {
        rotas['GET /api/visitantes'] = { status: 403 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');

        expect((await screen.findByRole('alert')).textContent).toMatch(/Apenas o Porteiro e o Administrador/);
    });
});

describe('Visitantes — registro', () => {
    async function abrirRegistro() {
        const alvo = await screen.findByRole('button', { name: /Novo visitante/ });
        await agir(() => fireEvent.click(alvo));
    }

    async function preencherERegistrar() {
        await abrirRegistro();
        await agir(() => fireEvent.change(screen.getByLabelText('Nome'), { target: { value: '  Daniela Rocha  ' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '111.222.333-44' } }));
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Registrar' })));
    }

    it('só habilita Registrar com nome e CPF completo (11 dígitos)', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirRegistro();
        const registrar = screen.getByRole('button', { name: 'Registrar' }) as HTMLButtonElement;
        expect(registrar.disabled).toBe(true);

        await agir(() => fireEvent.change(screen.getByLabelText('Nome'), { target: { value: 'Daniela Rocha' } }));
        await agir(() => fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '1112223334' } }));
        expect(registrar.disabled).toBe(true);

        await agir(() => fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '11122233344' } }));
        expect(registrar.disabled).toBe(false);
    });

    it('aplica a máscara ao digitar e envia o CPF só com dígitos', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirRegistro();
        await agir(() => fireEvent.change(screen.getByLabelText('CPF'), { target: { value: '11122233344' } }));

        expect((screen.getByLabelText('CPF') as HTMLInputElement).value).toBe('111.222.333-44');
    });

    it('envia o visitante à API e avisa que foi registrado', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/visitantes');
        await preencherERegistrar();

        expect(await screen.findByText('Visitante Daniela Rocha registrado.')).toBeTruthy();
        const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
        expect(JSON.parse(String(post[1]!.body))).toEqual({ nome: 'Daniela Rocha', cpf: '11122233344' });
    });

    it('mostra o erro da API dentro do diálogo quando o CPF já existe', async () => {
        rotas['POST /api/visitantes'] = { status: 409 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await preencherERegistrar();

        expect((await screen.findByRole('alert')).textContent).toBe('Já existe um visitante registrado com este CPF.');
        expect(screen.getByRole('dialog')).toBeTruthy();
    });
});

describe('Visitantes — inativação', () => {
    async function abrirConfirmacao() {
        const alvo = await screen.findByRole('button', { name: 'Inativar visitante Carlos Andrade' });
        await agir(() => fireEvent.click(alvo));
    }

    it('avisa que a ação anonimiza e é irreversível antes de confirmar', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirConfirmacao();

        const dialogo = await screen.findByRole('dialog');
        expect(within(dialogo).getByText(/anonimizados/)).toBeTruthy();
        expect(within(dialogo).getByText(/não pode ser desfeita/)).toBeTruthy();
    });

    it('inativa o visitante depois da confirmação', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirConfirmacao();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect(await screen.findByText(/Visitante Carlos Andrade inativado/)).toBeTruthy();
        expect(fetchMock.mock.calls.some(([url, init]) => String(url) === '/api/visitantes/v1/inativacao' && init?.method === 'POST')).toBe(true);
    });

    it('não chama a API se o usuário voltar', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirConfirmacao();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Voltar' })));

        expect(fetchMock.mock.calls.some(([url, init]) => String(url).includes('/inativacao') && init?.method === 'POST')).toBe(false);
    });

    it('mostra o aviso da API quando o visitante já estava inativo', async () => {
        rotas['POST /api/visitantes/v1/inativacao'] = { status: 409 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        await abrirConfirmacao();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Confirmar inativação/ })));

        expect((await screen.findByRole('alert')).textContent).toBe('O visitante já está inativo.');
    });
});

describe('Visitantes — detalhes e visitas', () => {
    it.each(['PORTEIRO', 'ADMINISTRADOR'] as const)('%s tem um botão de detalhes em cada visitante', async (perfil) => {
        iniciarSessaoDeTeste(perfil);
        renderizarApp('/visitantes');

        expect(await screen.findByRole('button', { name: 'Detalhes do visitante Carlos Andrade' })).toBeTruthy();
        expect(screen.getByRole('button', { name: 'Detalhes do visitante Beatriz Lima' })).toBeTruthy();
    });

    it('abre o pop-up com o visitante e as visitas, da mais recente para a mais antiga', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();

        expect(within(dialogo).getByText('Visitas de Carlos Andrade')).toBeTruthy();
        expect(within(dialogo).getByText('***.456.789-**')).toBeTruthy();
        const itens = within(within(dialogo).getByRole('list', { name: 'Visitas do visitante' })).getAllByRole('listitem');
        expect(itens).toHaveLength(2);
        expect(within(itens[0]).getByText('Unidade 202 – Bloco B')).toBeTruthy();
        expect(within(itens[0]).getByText(formatarDataHora(recente.dataEHoraVisita))).toBeTruthy();
        expect(within(itens[1]).getByText('Unidade 101 – Bloco A')).toBeTruthy();
        expect(ultimosParametros('/api/visitantes/v1/visitas').get('page')).toBe('0');
    });

    it('avisa quando o visitante ainda não tem visitas', async () => {
        rotas['GET /api/visitantes/v1/visitas'] = { status: 200, corpo: pagina<Visita>([]) };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();

        expect(await within(dialogo).findByText('Nenhuma visita registrada para este visitante.')).toBeTruthy();
    });

    it('navega entre as páginas de visitas', async () => {
        rotas['GET /api/visitantes/v1/visitas'] = { status: 200, corpo: pagina([recente, antiga], { totalElements: 7, totalPages: 2 }) };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();

        expect(await within(dialogo).findByText('Página 1 de 2')).toBeTruthy();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Próxima/ })));

        expect(ultimosParametros('/api/visitantes/v1/visitas').get('page')).toBe('1');
    });

    it('mostra o erro da API quando as visitas não carregam', async () => {
        rotas['GET /api/visitantes/v1/visitas'] = { status: 404 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();

        expect((await within(dialogo).findByRole('alert')).textContent).toBe('Visitante não encontrado.');
    });

    it('Fechar encerra o pop-up e cada visitante abre com as suas próprias visitas', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();
        await within(dialogo).findByText('Unidade 202 – Bloco B');
        await agir(() => fireEvent.click(within(dialogo).getAllByRole('button', { name: 'Fechar' })[0]));
        expect(screen.queryByRole('dialog')).toBeNull();

        const outro = await abrirDetalhes('Beatriz Lima');

        expect(within(outro).getByText('Visitas de Beatriz Lima')).toBeTruthy();
        expect(await within(outro).findByText('Unidade 303 – Bloco C')).toBeTruthy();
        expect(within(outro).queryByText('Unidade 202 – Bloco B')).toBeNull();
    });
});

describe('Visitantes — adicionar visita', () => {
    async function abrirFormulario() {
        const dialogo = await abrirDetalhes();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar visita/ })));
        await within(dialogo).findByLabelText('Unidade visitada');
        return dialogo;
    }

    it('carrega só as unidades ativas e exige a escolha da unidade', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirFormulario();

        expect(String(chamadas('GET', '/api/unidades/opcoes')[0][0])).toContain('status=ATIVO');
        const registrar = within(dialogo).getByRole('button', { name: 'Registrar visita' }) as HTMLButtonElement;
        expect(registrar.disabled).toBe(true);
        await escolherUnidade(within(dialogo).getByLabelText('Unidade visitada'), '101 a', '101 – Bloco A');
        expect(registrar.disabled).toBe(false);
    });

    it('envia visitante e unidade, avisa e recarrega as visitas desde a primeira página', async () => {
        iniciarSessaoDeTeste('ADMINISTRADOR');
        renderizarApp('/visitantes');
        const dialogo = await abrirFormulario();
        const antes = chamadas('GET', '/api/visitantes/v1/visitas').length;
        await escolherUnidade(within(dialogo).getByLabelText('Unidade visitada'), '101 a', '101 – Bloco A');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Registrar visita' })));

        expect(await within(dialogo).findByText('Visita registrada na unidade 101 – Bloco A.')).toBeTruthy();
        const [, init] = chamadas('POST', '/api/visitas')[0];
        expect(JSON.parse(String(init!.body))).toEqual({ idUnidadeDestino: 'u1', idVisitante: 'v1' });
        expect(chamadas('GET', '/api/visitantes/v1/visitas').length).toBeGreaterThan(antes);
        expect(ultimosParametros('/api/visitantes/v1/visitas').get('page')).toBe('0');
        expect(within(dialogo).queryByLabelText('Unidade visitada')).toBeNull();
    });

    it('mostra o erro da API dentro do pop-up e mantém o formulário aberto', async () => {
        rotas['POST /api/visitas'] = { status: 422 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirFormulario();
        await escolherUnidade(within(dialogo).getByLabelText('Unidade visitada'), '101 a', '101 – Bloco A');
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Registrar visita' })));

        expect((await within(dialogo).findByRole('alert')).textContent)
            .toBe('Não foi possível registrar a visita. Confira se o visitante e a unidade estão ativos.');
        expect(within(dialogo).getByLabelText('Unidade visitada')).toBeTruthy();
    });

    it('Cancelar fecha o formulário sem chamar a API', async () => {
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirFormulario();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: 'Cancelar' })));

        expect(within(dialogo).queryByLabelText('Unidade visitada')).toBeNull();
        expect(within(dialogo).getByRole('button', { name: /Adicionar visita/ })).toBeTruthy();
        expect(chamadas('POST', '/api/visitas')).toHaveLength(0);
    });

    it('avisa quando as unidades não carregam', async () => {
        rotas['GET /api/unidades/opcoes'] = { status: 500 };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar visita/ })));

        expect((await within(dialogo).findByRole('alert')).textContent).toMatch(/Não foi possível carregar as unidades/);
    });

    it('avisa quando não há unidades ativas', async () => {
        rotas['GET /api/unidades/opcoes'] = { status: 200, corpo: [] };
        iniciarSessaoDeTeste('PORTEIRO');
        renderizarApp('/visitantes');
        const dialogo = await abrirDetalhes();
        await agir(() => fireEvent.click(within(dialogo).getByRole('button', { name: /Adicionar visita/ })));

        expect(await within(dialogo).findByText('Não há unidades habitacionais ativas cadastradas.')).toBeTruthy();
    });
});
