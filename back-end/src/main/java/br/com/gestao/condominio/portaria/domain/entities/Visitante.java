package br.com.gestao.condominio.portaria.domain.entities;

import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.portaria.domain.enums.StatusVisitante;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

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
