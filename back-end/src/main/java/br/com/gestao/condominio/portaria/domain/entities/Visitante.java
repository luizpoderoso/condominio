package br.com.gestao.condominio.portaria.domain.entities;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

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

  @OneToMany(mappedBy = "visitante", fetch = FetchType.LAZY)
  private List<Visita> visitas = new ArrayList<>();

  public static Visitante registrar(String nome, String cpf) {
    Visitante visitante = new Visitante();
    visitante.setNome(nome);
    visitante.setCpf(cpf);
    return visitante;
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
