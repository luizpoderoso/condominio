package br.com.gestao.condominio.identidade.domain.entities;

import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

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
    public Sessao(UUID idUsuario, String token) {
        this.idUsuario = idUsuario;
        this.token = token;
        dataCriacao = Instant.now();
        dataExpiracao = Instant.now().plus(7, ChronoUnit.DAYS);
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

    public void revogar() {
        this.dataRevogacao = Instant.now();
    }
}
