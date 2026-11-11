package br.com.gestao.condominio.identidade.domain.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "sessao",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sessao_token", columnNames = {"token"})
        }
)
public class Sessao {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_sessao")
    private UUID id;

    @Column(name = "id_usuario", insertable = false, updatable = false)
    private UUID idUsuario;

    @Column(nullable = false, length = 512)
    private String token;

    @Column(name = "data_criacao", nullable = false)
    private Instant dataCriacao;

    @Column(name = "data_expiracao", nullable = false)
    private Instant dataExpiracao;

    @Column(name = "data_revogacao")
    private Instant dataRevogacao;
}
