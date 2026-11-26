import { useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { DialogFooter } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { formatarCpf, somenteDigitos } from "@/lib/cpf";
import { dataDeHoje, somarDias } from "@/lib/datas";
import { MIN_SENHA } from "@/lib/senha";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { AtualizarUsuarioRequest, CadastrarUsuarioRequest, Usuario } from "@/services/identidade/tipos";

/** Restrições do CadastrarUsuarioRequestDTO e do AtualizarUsuarioRequestDTO (Dicionário de Dados do Usuário). */
const MAX_NOME = 120;
const TAMANHO_CPF = 11;
/** Validação simples, no mesmo espírito do @Email do back-end (que dá a palavra final). */
const EMAIL_VALIDO = /^[^\s@]+@[^\s@]+$/;

type Props =
  | { modo: "criacao"; aoEnviar: (dados: CadastrarUsuarioRequest) => Promise<void>; aoCancelar: () => void }
  | { modo: "edicao"; usuario: Usuario; aoEnviar: (dados: AtualizarUsuarioRequest) => Promise<void>; aoCancelar: () => void };

/**
 * Formulário de dados cadastrais do usuário, usado no cadastro e na edição.
 * Na edição não há senha, os campos vêm preenchidos e só os campos alterados são enviados (PATCH).
 * O componente começa a partir do usuário recebido: use `key` para reiniciá-lo ao trocar de usuário.
 */
export function FormularioUsuario(props: Props) {
  const edicao = props.modo === "edicao";
  const inicial = props.modo === "edicao" ? props.usuario : null;

  const [valores, setValores] = useState({
    nomeCompleto: inicial?.nomeCompleto ?? "",
    email: inicial?.email ?? "",
    cpf: inicial?.cpf ?? "",
    dataNascimento: inicial?.dataNascimento ?? "",
    senha: "",
    confirmacaoSenha: "",
  });
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  const dados = {
    nomeCompleto: valores.nomeCompleto.trim(),
    email: valores.email.trim(),
    cpf: valores.cpf,
    dataNascimento: valores.dataNascimento,
  };

  /** Na edição, só o que mudou em relação ao usuário atual. */
  const alterados: AtualizarUsuarioRequest = inicial
    ? Object.fromEntries(Object.entries(dados).filter(([campo, valor]) => valor !== inicial[campo as keyof typeof dados]))
    : {};

  const dataMaxima = somarDias(dataDeHoje(), -1); // o back-end exige data de nascimento no passado
  const emailInvalido = dados.email !== "" && !EMAIL_VALIDO.test(dados.email);
  const senhaCurta = valores.senha !== "" && valores.senha.length < MIN_SENHA;
  const senhasDiferentes = valores.confirmacaoSenha !== "" && valores.confirmacaoSenha !== valores.senha;

  const dadosValidos =
    dados.nomeCompleto !== "" &&
    EMAIL_VALIDO.test(dados.email) &&
    dados.cpf.length === TAMANHO_CPF &&
    dados.dataNascimento !== "" && dados.dataNascimento <= dataMaxima;
  const senhaValida = valores.senha.length >= MIN_SENHA && valores.confirmacaoSenha === valores.senha;
  const podeEnviar = dadosValidos && !enviando && (edicao ? Object.keys(alterados).length > 0 : senhaValida);

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      if (props.modo === "edicao") await props.aoEnviar(alterados);
      else await props.aoEnviar({ ...dados, senha: valores.senha });
    } catch (e) {
      setErro(mensagem(e));
      setEnviando(false); // em caso de sucesso o diálogo é fechado pelo componente pai
    }
  }

  const textoBotao = edicao ? (enviando ? "Salvando…" : "Salvar") : (enviando ? "Cadastrando…" : "Cadastrar");

  return (
    <form onSubmit={enviar} className="space-y-4">
      <div className="space-y-2">
        <Label htmlFor="nome-usuario">Nome completo</Label>
        <Input id="nome-usuario" autoComplete="off" maxLength={MAX_NOME} value={valores.nomeCompleto}
          onChange={(e) => setValores({ ...valores, nomeCompleto: e.target.value })} />
        <p className="text-right text-xs text-muted-foreground">{valores.nomeCompleto.length}/{MAX_NOME}</p>
      </div>
      <div className="space-y-2">
        <Label htmlFor="email-usuario">E-mail</Label>
        <Input id="email-usuario" type="email" autoComplete="off" placeholder="nome@exemplo.com" value={valores.email}
          aria-invalid={emailInvalido} onChange={(e) => setValores({ ...valores, email: e.target.value })} />
        {emailInvalido && <p className="text-xs text-destructive">Informe um e-mail válido.</p>}
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="space-y-2">
          <Label htmlFor="cpf-usuario">CPF</Label>
          <Input id="cpf-usuario" inputMode="numeric" autoComplete="off" placeholder="000.000.000-00" value={formatarCpf(valores.cpf)}
            onChange={(e) => setValores({ ...valores, cpf: somenteDigitos(e.target.value).slice(0, TAMANHO_CPF) })} />
          <p className="text-right text-xs text-muted-foreground">{valores.cpf.length}/{TAMANHO_CPF}</p>
        </div>
        <div className="space-y-2">
          <Label htmlFor="nascimento-usuario">Data de nascimento</Label>
          <Input id="nascimento-usuario" type="date" max={dataMaxima} value={valores.dataNascimento}
            onChange={(e) => setValores({ ...valores, dataNascimento: e.target.value })} />
        </div>
      </div>
      {!edicao && (
        <div className="grid gap-4 sm:grid-cols-2">
          <div className="space-y-2">
            <Label htmlFor="senha-usuario">Senha</Label>
            <Input id="senha-usuario" type="password" autoComplete="new-password" value={valores.senha}
              aria-invalid={senhaCurta} onChange={(e) => setValores({ ...valores, senha: e.target.value })} />
            <p className={senhaCurta ? "text-xs text-destructive" : "text-xs text-muted-foreground"}>Mínimo de {MIN_SENHA} caracteres.</p>
          </div>
          <div className="space-y-2">
            <Label htmlFor="confirmacao-senha-usuario">Confirmar senha</Label>
            <Input id="confirmacao-senha-usuario" type="password" autoComplete="new-password" value={valores.confirmacaoSenha}
              aria-invalid={senhasDiferentes} onChange={(e) => setValores({ ...valores, confirmacaoSenha: e.target.value })} />
            {senhasDiferentes && <p className="text-xs text-destructive">As senhas não conferem.</p>}
          </div>
        </div>
      )}
      {erro && <p role="alert" className="text-sm text-destructive">{erro}</p>}
      <DialogFooter className="gap-2">
        <Button type="button" variant="outline" onClick={props.aoCancelar} disabled={enviando}>Cancelar</Button>
        <Button type="submit" disabled={!podeEnviar}>{textoBotao}</Button>
      </DialogFooter>
    </form>
  );
}
