package br.com.gestao.condominio.identidade.domain.entities;

import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(
        name = "sessao",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sessao_token", columnNames = {"token"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Sessao {
    public Sessao(UUID idUsuario, String token, Papel papel) {
        this.idUsuario = idUsuario;
        this.token = token;
        dataCriacao = Instant.now();
        dataExpiracao = Instant.now().plus(7, ChronoUnit.DAYS);
        this.papel = papel;
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_sessao")
    private UUID id;

    @Column(name = "id_usuario", nullable = false)
    private UUID idUsuario;

    @Column(nullable = false, length = 512)
    private String token;

    @Column(name = "data_criacao", nullable = false)
    private Instant dataCriacao;

    @Column(name = "data_expiracao", nullable = false)
    private Instant dataExpiracao;

    @Column(name = "data_revogacao")
    private Instant dataRevogacao;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false)
    private Papel papel;

    public void revogar() {
        this.dataRevogacao = Instant.now();
    }

    public boolean ehValida() {
        return dataRevogacao == null && Instant.now().isBefore(this.dataExpiracao);
    }
}
