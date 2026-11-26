package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Entity
@Table(name = "espaco_de_lazer")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class EspacoDeLazer {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_espaco")
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String nome;

    @Column(name = "capacidade_maxima", nullable = false)
    private Integer capacidadeMaxima;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private StatusAtividade status;

    // Na listagem paginada, os turnos dos espaços da página são carregados em uma única consulta
    @BatchSize(size = 50)
    @OneToMany(mappedBy = "espaco", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Turno> turnos = new ArrayList<>();

    /** Horário de um turno informado no cadastro ou na edição. Um id nulo indica um turno novo. */
    public record DadosTurno(UUID id, LocalTime inicio, LocalTime termino) {
    }

    /** Cadastra um novo espaço com seus turnos. Todo espaço nasce ativo. */
    public static EspacoDeLazer cadastrar(String nome, int capacidadeMaxima, List<DadosTurno> turnos) {
        validarHorarios(turnos);

        EspacoDeLazer espaco = new EspacoDeLazer();
        espaco.nome = nome;
        espaco.capacidadeMaxima = capacidadeMaxima;
        espaco.status = StatusAtividade.ATIVO;
        turnos.forEach(turno -> espaco.adicionarTurno(turno.inicio(), turno.termino()));
        return espaco;
    }

    /**
     * Atualiza os dados do espaço e seus turnos: turnos com id são mantidos (e alterados, se o horário mudou),
     * turnos sem id são criados e os turnos atuais que não foram informados são removidos.
     * Um turno que já tem reservas não pode ser removido nem ter o horário alterado, para preservar o histórico.
     */
    public void atualizar(String nome, int capacidadeMaxima, List<DadosTurno> novosTurnos, Predicate<UUID> turnoTemReserva) {
        validarHorarios(novosTurnos);

        Map<UUID, Turno> atuais = turnos.stream().collect(Collectors.toMap(Turno::getId, Function.identity()));
        Set<UUID> idsInformados = novosTurnos.stream()
                .map(DadosTurno::id)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (!atuais.keySet().containsAll(idsInformados))
            throw new RegraDeNegocioException("Turno informado não pertence a este espaço de lazer");

        for (Turno turno : atuais.values()) {
            if (!idsInformados.contains(turno.getId()) && turnoTemReserva.test(turno.getId()))
                throw new ConflitoException("O turno " + descrever(turno) + " possui reservas e não pode ser removido");
        }

        for (DadosTurno dados : novosTurnos) {
            if (dados.id() == null) continue;
            Turno turno = atuais.get(dados.id());
            boolean horarioMudou = !turno.getHorarioInicio().equals(dados.inicio())
                    || !turno.getHorarioTermino().equals(dados.termino());
            if (!horarioMudou) continue;
            if (turnoTemReserva.test(turno.getId()))
                throw new ConflitoException("O turno " + descrever(turno) + " possui reservas e não pode ter o horário alterado");
            turno.setHorarioInicio(dados.inicio());
            turno.setHorarioTermino(dados.termino());
        }

        turnos.removeIf(turno -> !idsInformados.contains(turno.getId()));
        novosTurnos.stream()
                .filter(dados -> dados.id() == null)
                .forEach(dados -> adicionarTurno(dados.inicio(), dados.termino()));

        this.nome = nome;
        this.capacidadeMaxima = capacidadeMaxima;
    }

    /** Reativa o espaço, que volta a aceitar novas reservas. */
    public void ativar() {
        if (estaAtivo())
            throw new ConflitoException("O espaço de lazer já está ativo");

        this.status = StatusAtividade.ATIVO;
    }

    /**
     * Inativa o espaço (soft delete): ele deixa de aceitar novas reservas e o histórico é preservado.
     * Não é permitido enquanto houver reservas ativas de hoje em diante.
     */
    public void inativar(boolean possuiReservasFuturas) {
        if (!estaAtivo())
            throw new ConflitoException("O espaço de lazer já está inativo");

        if (possuiReservasFuturas)
            throw new ConflitoException("O espaço de lazer possui reservas ativas a partir de hoje e não pode ser inativado");

        this.status = StatusAtividade.INATIVO;
    }

    public boolean estaAtivo() {
        return this.status == StatusAtividade.ATIVO;
    }

    /** Turnos ordenados pelo horário de início. */
    public List<Turno> getTurnosOrdenados() {
        return turnos.stream().sorted(Comparator.comparing(Turno::getHorarioInicio)).toList();
    }

    private void adicionarTurno(LocalTime inicio, LocalTime termino) {
        Turno turno = new Turno();
        turno.setEspaco(this);
        turno.setHorarioInicio(inicio);
        turno.setHorarioTermino(termino);
        turnos.add(turno);
    }

    /** Ao menos um turno, cada um começando antes de terminar, e sem sobreposição entre eles. */
    private static void validarHorarios(List<DadosTurno> turnos) {
        if (turnos.isEmpty())
            throw new RegraDeNegocioException("O espaço de lazer deve ter ao menos um turno");

        for (DadosTurno turno : turnos) {
            if (!turno.inicio().isBefore(turno.termino()))
                throw new RegraDeNegocioException("O turno " + descrever(turno.inicio(), turno.termino())
                        + " deve começar antes de terminar");
        }

        List<DadosTurno> ordenados = turnos.stream().sorted(Comparator.comparing(DadosTurno::inicio)).toList();
        for (int i = 1; i < ordenados.size(); i++) {
            DadosTurno anterior = ordenados.get(i - 1);
            DadosTurno atual = ordenados.get(i);
            if (atual.inicio().isBefore(anterior.termino()))
                throw new RegraDeNegocioException("Os turnos " + descrever(anterior.inicio(), anterior.termino())
                        + " e " + descrever(atual.inicio(), atual.termino()) + " se sobrepõem");
        }
    }

    private static String descrever(Turno turno) {
        return descrever(turno.getHorarioInicio(), turno.getHorarioTermino());
    }

    private static String descrever(LocalTime inicio, LocalTime termino) {
        return "das " + inicio.format(HORA) + " às " + termino.format(HORA);
    }
}
