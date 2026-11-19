package br.com.gestao.condominio.identidade.infrastructure.specifications;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Manter usuários: filtragem da listagem.
 * Verifica que cada filtro vira o predicado esperado, sem banco.
 */
@SuppressWarnings({"unchecked", "rawtypes"})
class UsuarioSpecificationsTest {

    Root<Usuario> root;
    CriteriaQuery<?> query;
    CriteriaBuilder criteriaBuilder;
    Path caminhoNome;
    Path<Object> caminhoStatus;
    Expression<String> nomeMinusculo;

    @BeforeEach
    void preparar() {
        root = mock(Root.class);
        query = mock(CriteriaQuery.class);
        criteriaBuilder = mock(CriteriaBuilder.class);
        caminhoNome = mock(Path.class);
        caminhoStatus = mock(Path.class);
        nomeMinusculo = mock(Expression.class);

        when(root.get("nomeCompleto")).thenReturn(caminhoNome);
        when(root.get("status")).thenReturn(caminhoStatus);
        when(criteriaBuilder.lower(caminhoNome)).thenReturn(nomeMinusculo);
    }

    @Test
    void nomeCompletoContemComparaONomeEmMinusculasComLike() {
        Predicate esperado = mock(Predicate.class);
        when(criteriaBuilder.like(nomeMinusculo, "%maria%")).thenReturn(esperado);

        Predicate predicado = UsuarioSpecifications.nomeCompletoContem("maria").toPredicate(root, query, criteriaBuilder);

        assertThat(predicado).isSameAs(esperado);
        verify(criteriaBuilder).lower(caminhoNome);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Maria          | %maria%",
            "MARIA DA SILVA | %maria da silva%",
            "'  Maria  '    | %maria%",
            "Ítalo          | %ítalo%"
    })
    void nomeCompletoContemNormalizaOTermo(String termo, String padraoEsperado) {
        UsuarioSpecifications.nomeCompletoContem(termo).toPredicate(root, query, criteriaBuilder);

        verify(criteriaBuilder).like(nomeMinusculo, padraoEsperado);
    }

    @ParameterizedTest
    @EnumSource(StatusUsuario.class)
    void comStatusFiltraPeloStatusInformado(StatusUsuario status) {
        Predicate esperado = mock(Predicate.class);
        when(criteriaBuilder.equal(caminhoStatus, status)).thenReturn(esperado);

        Predicate predicado = UsuarioSpecifications.comStatus(status).toPredicate(root, query, criteriaBuilder);

        assertThat(predicado).isSameAs(esperado);
    }

    @ParameterizedTest
    @EnumSource(Papel.class)
    void comPapelFazJoinComPapeisEFiltraPeloPapelInformado(Papel papel) {
        Join joinPapeis = mock(Join.class);
        Path caminhoPapel = mock(Path.class);
        Predicate esperado = mock(Predicate.class);
        when(root.join("papeis")).thenReturn(joinPapeis);
        when(joinPapeis.get("papel")).thenReturn(caminhoPapel);
        when(criteriaBuilder.equal(caminhoPapel, papel)).thenReturn(esperado);

        Predicate predicado = UsuarioSpecifications.comPapel(papel).toPredicate(root, query, criteriaBuilder);

        assertThat(predicado).isSameAs(esperado);
        verify(root).join("papeis");
    }
}
