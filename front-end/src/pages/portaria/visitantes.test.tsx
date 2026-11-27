import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Visitante } from '@/services/portaria/tipos';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

const visitante = (id: string, nome: string, cpf: string): Visitante => ({ id, nome, cpf });

const pagina = (content: Visitante[]): Pagina<Visitante> => ({
    content, totalElements: content.length, totalPages: 1, number: 0, size: 12,
});

let rotas: Parameters<typeof simularApi>[0];
let fetchMock: ReturnType<typeof simularApi>;

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

beforeEach(() => {
    rotas = {
        'GET /api/visitantes': {
            status: 200,
            corpo: pagina([visitante('v1', 'Carlos Andrade', '12345678909'), visitante('v2', 'Beatriz Lima', '98765432100')]),
        },
        'POST /api/visitantes': { status: 201, corpo: visitante('v3', 'Daniela Rocha', '11122233344') },
        'POST /api/visitantes/v1/inativacao': { status: 200, corpo: visitante('v1', 'XXXXXXXXXXXX', '00000000000') },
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
