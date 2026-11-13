package br.com.gestao.condominio.comunicacao;

import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

/** Cria chamados e unidades para os testes sem precisar de banco (o construtor do Chamado é protegido). */
public final class ChamadoFabrica {

    private ChamadoFabrica() {
    }

    public static UnidadeHabitacional unidade(String nome, String bloco) {
        UnidadeHabitacional unidade = new UnidadeHabitacional();
        unidade.setId(UUID.randomUUID());
        unidade.setNome(nome);
        unidade.setBloco(bloco);
        return unidade;
    }

    /** Chamado ABERTO, sem histórico, com id gerado. */
    public static Chamado aberto(UnidadeHabitacional unidade, String titulo, Instant dataAbertura) {
        Chamado chamado = BeanUtils.instantiateClass(Chamado.class);
        ReflectionTestUtils.setField(chamado, "id", UUID.randomUUID());
        ReflectionTestUtils.setField(chamado, "unidade", unidade);
        ReflectionTestUtils.setField(chamado, "titulo", titulo);
        ReflectionTestUtils.setField(chamado, "descricao", "Descrição de " + titulo);
        ReflectionTestUtils.setField(chamado, "dataAbertura", dataAbertura);
        ReflectionTestUtils.setField(chamado, "status", StatusChamado.ABERTO);
        return chamado;
    }
}
