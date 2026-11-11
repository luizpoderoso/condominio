package br.com.gestao.condominio.espacos.domain.entities;

import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

// Importar a classe Usuario do Módulo de Identidade
import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "unidade_habitacional", uniqueConstraints = {
    @UniqueConstraint(name = "uk_unidade_bloco", columnNames = {"nome", "bloco"})
})
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class UnidadeHabitacional {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @EqualsAndHashCode.Include
    @Column(name = "id_unidade")
    private UUID id;

    @Column(nullable = false, length = 10)
    private String nome;

    @Column(nullable = false, length = 20)
    private String bloco;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status_atividade", nullable = false)
    private StatusAtividade statusAtividade;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status_inadimplencia", nullable = false)
    private StatusInadimplencia statusInadimplencia;

    @OneToMany(mappedBy = "unidade", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<VinculoHabitacional> vinculos = new ArrayList<>();

    /**
     * Método utilitário para navegação:
     * Retorna a lista de usuários (moradores) associados a esta unidade.
     */
    public List<Usuario> getUsuarios() {
        return vinculos.stream()
                .map(VinculoHabitacional::getUsuario)
                .toList();
    }
}