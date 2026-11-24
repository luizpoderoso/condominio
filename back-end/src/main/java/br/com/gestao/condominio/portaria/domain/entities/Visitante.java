package br.com.gestao.condominio.portaria.domain.entities;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "visitante")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Visitante {
  @Id
  @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
  @EqualsAndHashCode.Include
  @Column(name = "id_visitante")
  private UUID id;

  @Column(nullable = false, length = 120)
  private String nome;

  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable = false, unique = true, length = 11)
  private String cpf;

  @Enumerated(EnumType.STRING)
  @JdbcTypeCode(SqlTypes.NAMED_ENUM)
  @Column(nullable = false)
  private StatusVisitante status = StatusVisitante.ATIVO;

  @OneToMany(mappedBy = "visitante", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
  private List<Visita> visitas = new ArrayList<>();

  public static Visitante registrar(String nome, String cpf) {
    Visitante visitante = new Visitante();
    visitante.setNome(nome);
    visitante.setCpf(cpf);
    return visitante;
  }

  public Visita registrarVisita(UnidadeHabitacional unidadeDestino, Instant dataEHoraVisita) {
    if (this.status == StatusVisitante.INATIVO) {
      throw new RegraDeNegocioException("Não é possivel registrar a visita de um visitante inativo");
    }

    Visita novaVisita = new Visita();
    novaVisita.setVisitante(this);
    novaVisita.setUnidadeDestino(unidadeDestino);
    novaVisita.setDataEHoraVisita(dataEHoraVisita);
    this.visitas.add(novaVisita);
    return novaVisita;
  }

  public void inativar() {
    if (this.status == StatusVisitante.INATIVO) {
      throw new ConflitoException("O visitante já está inativo");
    }

    this.nome = "XXXXXXXXXXXX";
    this.cpf = "00000000000";
    this.status = StatusVisitante.INATIVO;
  }
}
