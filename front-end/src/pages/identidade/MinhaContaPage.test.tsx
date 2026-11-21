import { act, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { lerSessao } from '@/auth/sessaoArmazenada';
import { iniciarSessaoDeTeste, renderizarApp, simularApi } from '@/test/utils';

/** Executa a interação e espera as respostas assíncronas da API. */
const agir = (interacao: () => void) => act(async () => interacao());

async function confirmarInativacao() {
    await agir(() => fireEvent.click(screen.getByRole('button', { name: /Inativar minha conta/ })));
    const modal = screen.getByRole('dialog');
    await agir(() => fireEvent.click(within(modal).getByRole('button', { name: /Confirmar inativação/ })));
}

afterEach(() => {
    vi.unstubAllGlobals();
    localStorage.clear();
});

describe('Minha conta — inativar a própria conta', () => {
    it('exibe os dados do usuário logado', () => {
        iniciarSessaoDeTeste('SINDICO');
        renderizarApp('/minha-conta');

        expect(screen.getByRole('heading', { name: 'Minha conta' })).toBeTruthy();
        expect(screen.getAllByText('Maria Souza').length).toBeGreaterThan(0);
        expect(screen.getByText('maria@condominio.com')).toBeTruthy();
        expect(screen.queryByText('CPF')).toBeNull();
        expect(screen.queryByText('Data de nascimento')).toBeNull();
    });

    it('pede confirmação e só chama a API ao confirmar', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({ 'POST /api/auth/inativar': { status: 200 } });
        renderizarApp('/minha-conta');

        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Inativar minha conta/ })));
        expect(screen.getByRole('dialog')).toBeTruthy();
        await agir(() => fireEvent.click(screen.getByRole('button', { name: 'Voltar' })));

        expect(screen.queryByRole('dialog')).toBeNull();
        expect(fetchMock).not.toHaveBeenCalled();
    });

    it('inativa a conta, encerra a sessão e mostra o aviso no login', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({ 'POST /api/auth/inativar': { status: 200 } });
        renderizarApp('/minha-conta');

        await confirmarInativacao();

        expect(fetchMock).toHaveBeenCalledWith('/api/auth/inativar', expect.objectContaining({ method: 'POST' }));
        expect(await screen.findByText(/Sua conta foi inativada/)).toBeTruthy();
        expect(screen.getByLabelText('E-mail')).toBeTruthy();
        expect(lerSessao()).toBeNull();
    });

    it('mantém a sessão e mostra o erro no modal quando há pendências financeiras', async () => {
        iniciarSessaoDeTeste();
        simularApi({
            'POST /api/auth/inativar': {
                status: 422,
                corpo: { detail: 'O usuário não pode ser inativado se possuir pendências financeiras.' },
            },
        });
        renderizarApp('/minha-conta');

        await confirmarInativacao();

        const modal = screen.getByRole('dialog');
        expect(within(modal).getByRole('alert').textContent).toContain('pendências financeiras');
        expect(lerSessao()).not.toBeNull();
    });
});

describe('Minha conta — atualizar dados cadastrais', () => {
    const preencher = (rotulo: string, valor: string) =>
        fireEvent.change(within(screen.getByRole('dialog')).getByLabelText(rotulo), { target: { value: valor } });

    async function abrirEdicao() {
        await agir(() => fireEvent.click(screen.getByRole('button', { name: /Editar dados/ })));
    }

    async function salvar() {
        await agir(() => fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Salvar alterações' })));
    }

    it('envia só os campos alterados e mostra os dados novos', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({
            'PATCH /api/perfil-usuario/meu-perfil': {
                status: 200,
                corpo: {
                    id: 'usuario-1',
                    nomeCompleto: 'Maria Souza Lima',
                    cpf: '00000000000',
                    email: 'maria.lima@condominio.com',
                    dataNascimento: '1990-05-20',
                    status: 'ATIVO',
                    papeis: ['MORADOR'],
                },
            },
        });
        renderizarApp('/minha-conta');

        await abrirEdicao();
        preencher('Nome completo', 'Maria Souza Lima');
        preencher('E-mail', ' Maria.Lima@condominio.com ');
        preencher('Senha atual', 'senha123');
        await salvar();

        const [, init] = fetchMock.mock.calls[0];
        expect(init?.method).toBe('PATCH');
        expect(JSON.parse(String(init?.body))).toEqual({
            nomeCompleto: 'Maria Souza Lima',
            email: 'maria.lima@condominio.com',
            senhaAtual: 'senha123',
        });

        expect(screen.queryByRole('dialog')).toBeNull();
        expect(screen.getByText('Dados atualizados com sucesso.')).toBeTruthy();
        expect(screen.getByText('maria.lima@condominio.com')).toBeTruthy();
        expect(lerSessao()?.usuario.nomeCompleto).toBe('Maria Souza Lima');
    });

    it('mantém o modal aberto e mostra o erro quando a senha atual não confere', async () => {
        iniciarSessaoDeTeste();
        simularApi({
            'PATCH /api/perfil-usuario/meu-perfil': { status: 422, corpo: { detail: 'A senha atual não confere' } },
        });
        renderizarApp('/minha-conta');

        await abrirEdicao();
        preencher('Nome completo', 'Outro Nome');
        preencher('Senha atual', 'errada');
        await salvar();

        const modal = screen.getByRole('dialog');
        expect(within(modal).getByRole('alert').textContent).toBe('A senha atual não confere');
        expect(lerSessao()?.usuario.nomeCompleto).toBe('Maria Souza');
    });

    it('não chama a API quando a nova senha tem menos de 8 caracteres', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({});
        renderizarApp('/minha-conta');

        await abrirEdicao();
        preencher('Nova senha', 'senha12');
        preencher('Confirmar nova senha', 'senha12');
        preencher('Senha atual', 'senha123');
        await salvar();

        expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toBe('A nova senha deve ter no mínimo 8 caracteres.');
        expect(fetchMock).not.toHaveBeenCalled();
    });

    it('não chama a API quando a confirmação da nova senha é diferente', async () => {
        iniciarSessaoDeTeste();
        const fetchMock = simularApi({});
        renderizarApp('/minha-conta');

        await abrirEdicao();
        preencher('Nova senha', 'novaSenha1');
        preencher('Confirmar nova senha', 'outraSenha');
        preencher('Senha atual', 'senha123');
        await salvar();

        expect(within(screen.getByRole('dialog')).getByRole('alert').textContent).toContain('confirmação não confere');
        expect(fetchMock).not.toHaveBeenCalled();
    });
});
