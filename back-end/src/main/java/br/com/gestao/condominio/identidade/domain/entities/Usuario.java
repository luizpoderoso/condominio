package br.com.gestao.condominio.identidade.domain.entities;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

@Entity
@Table(
        name = "usuario",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_usuario_email", columnNames = {"email"}),
                @UniqueConstraint(name = "uk_usuario_cpf", columnNames = {"cpf"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Usuario {
    /** @param hoje data atual no fuso do condomínio, para conferir a maioridade */
    public Usuario(String nomeCompleto, String email, String cpf, LocalDate dataNascimento, String senha, LocalDate hoje) {
        this.nomeCompleto = nomeCompleto;
        this.email = email;
        this.cpf = cpf;
        setDataNascimento(dataNascimento, hoje); // Garante a idade mínima de 18 anos
        this.senha = senha;
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_usuario")
    private UUID id;

    @Column(name = "nome_completo", nullable = false, length = 120)
    private String nomeCompleto;

    @Column(nullable = false, length = 255)
    private String email;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(nullable = false, length = 11)
    private String cpf;

    @Column(name = "data_nascimento", nullable = false)
    @Setter(AccessLevel.NONE) // o setter gerado não validaria a maioridade
    private LocalDate dataNascimento;

    @Column(nullable = false, length = 255)
    private String senha;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false)
    @Setter(AccessLevel.NONE)
    private StatusUsuario status = StatusUsuario.ATIVO;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "id_usuario", nullable = false)
    private final List<PapelUsuario> papeis = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "id_usuario", insertable = false, updatable = false)
    private final List<Sessao> sessoes = new ArrayList<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "usuario", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VinculoHabitacional> vinculos = new ArrayList<>();

    public void setStatus(StatusUsuario statusNovo, IFinancasIntegrationService financasIntegrationService) {
        if (status == statusNovo)
            throw new ConflitoException("Usuário já possui esse status.");

        if (statusNovo == StatusUsuario.INATIVO) {
            // Não pode inativar quando possui vínculos habitacionais
            if (!vinculos.isEmpty())
                throw new RegraDeNegocioException("Não é possível inativar um usuário que possui vínculo a uma unidade habitacional.");

            // Não pode inativar com pendências financeiras
            boolean possuiPendencias = financasIntegrationService.usuarioPossuiPendenciasFinanceiras(this);
            if (possuiPendencias)
                throw new RegraDeNegocioException("O usuário não pode ser inativado se possuir pendências financeiras.");

            nomeCompleto = "Usuário Anonimizado";
            email = "anonimo@cond.com.br";
            cpf = "00000000000";
            dataNascimento = LocalDate.MIN;
        }

        this.status = statusNovo;
    }

    /** Dados cadastrais de um usuário inativo (anonimizado) não podem ser editados. */
    public void garantirQuePodeSerEditado() {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível editar dados cadastrais de um usuário inativo.");
    }

    /** Usuários inativos não podem ter a senha redefinida. Conferido antes de gerar a nova senha. */
    public void garantirQueSenhaPodeSerRedefinida() {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível redefinir a senha de um usuário inativo");
    }

    /** Troca a senha por uma nova (já codificada). */
    public void redefinirSenha(String senhaCodificada) {
        garantirQueSenhaPodeSerRedefinida();
        this.senha = senhaCodificada;
    }

    public void atualizarDadosCadastrais (String nomeCompleto, String cpf, LocalDate dataNascimento, LocalDate hoje){

        if (nomeCompleto != null && !nomeCompleto.isBlank()) {
                this.nomeCompleto = nomeCompleto.trim();
        }
        if (cpf != null){
            this.cpf = cpf;
        }
        if (dataNascimento != null){
            if (Period.between(dataNascimento, hoje).getYears() < 18) {
                throw new RegraDeNegocioException("Não é possível cadastrar usuários menores de 18 anos");
            }
            else{
                this.dataNascimento = dataNascimento;
            }
        }

    }

    public void atualizarCredenciais (String email, String senha){
        if(email != null){
            this.email = email;
        }
        if(senha != null){
            this.senha = senha;
        }
    }

    public void setDataNascimento(LocalDate dataNascimento, LocalDate hoje) {
        // Limite de capacidade civil: pelo menos 18 anos
        if (dataNascimento == null || dataNascimento.plusYears(18).isAfter(hoje)) {
            throw new RegraDeNegocioException("O usuário deve ter pelo menos 18 anos.");
        }
        this.dataNascimento = dataNascimento;
    }

    public void adicionarPapel(Papel papel) {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível gerenciar papéis de um usuário inativo.");

        if (papeis.stream().anyMatch(papelUsuario -> papelUsuario.getPapel() == papel))
            throw new ConflitoException("O usuário já possui esse papel");

        PapelUsuario novoPapel = new PapelUsuario();
        novoPapel.setPapel(papel);
        papeis.add(novoPapel);
    }

    public void removerPapel(UUID idPapel) {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível gerenciar papéis de um usuário inativo.");

        // O morador não pode perder o papel enquanto ainda tiver vínculo com alguma unidade habitacional
        boolean ehPapelDeMorador = papeis.stream()
                .anyMatch(papelUsuario -> papelUsuario.getId().equals(idPapel) && papelUsuario.getPapel() == Papel.MORADOR);
        if (ehPapelDeMorador && !vinculos.isEmpty())
            throw new RegraDeNegocioException("O usuário possui vínculo com uma unidade habitacional. Remova o vínculo antes de desvincular o papel de Morador.");

        papeis.removeIf(papelUsuario -> papelUsuario.getId().equals(idPapel));
    }

    public void adicionarVinculo(UUID idUnidade) {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível gerenciar vínculos habitacionais de um usuário inativo.");

        if (papeis.stream().noneMatch(papelUsuario -> papelUsuario.getPapel() == Papel.MORADOR))
            throw new RegraDeNegocioException("O usuário precisa ser morador para ser vinculado a uma unidade habitacional.");

        if (vinculos.stream().anyMatch(vinculo -> vinculo.getIdUnidade().equals(idUnidade)))
            throw new ConflitoException("O usuário já está vinculado a essa unidade habitacional.");

        VinculoHabitacional vinculo = new VinculoHabitacional();
        vinculo.setIdUsuario(id);
        vinculo.setIdUnidade(idUnidade);
        vinculos.add(vinculo);
    }

    public void removerVinculo(UUID idVinculo) {
        if (status == StatusUsuario.INATIVO)
            throw new RegraDeNegocioException("Não é possível gerenciar vínculos habitacionais de um usuário inativo.");

        if (vinculos.stream().noneMatch(vinculo -> vinculo.getId().equals(idVinculo)))
            throw new RecursoNaoEncontradoException("O vínculo não foi encontrado.");

        vinculos.removeIf(vinculo -> vinculo.getId().equals(idVinculo));
    }
}