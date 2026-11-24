package br.com.gestao.condominio.comunicacao.domain.entities;

import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcType;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "comunicado")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Comunicado {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "id_comunicado")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false, updatable = false)
    private Usuario emissor;

    @Column(name = "titulo", nullable = false, length = 100)
    private String titulo;

    @Column(name = "conteudo", nullable = false, columnDefinition = "TEXT")
    private String conteudo;

    @Enumerated(EnumType.STRING)
    @JdbcType(PostgreSQLEnumJdbcType.class)
    @Column(name = "status", nullable = false)
    private StatusComunicado status;

    @Column(name = "data_publicacao", nullable = false, updatable = false)
    private Instant dataPublicacao;

    public static Comunicado publicar(Usuario emissor, String titulo, String conteudo, Instant agora) {
        Comunicado comunicado = new Comunicado();
        comunicado.emissor = emissor;
        comunicado.titulo = titulo;
        comunicado.conteudo = conteudo;
        comunicado.status = StatusComunicado.ATIVO;
        comunicado.dataPublicacao = agora;
        return comunicado;
    }

    public void inativar() {
        if (this.status == StatusComunicado.INATIVO)
            throw new ConflitoException("Comunicado já está inativo");

        this.status = StatusComunicado.INATIVO;
    }
}
