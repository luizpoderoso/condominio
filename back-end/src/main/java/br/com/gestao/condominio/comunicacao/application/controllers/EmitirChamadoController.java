package br.com.gestao.condominio.comunicacao.application.controllers;

import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoRequestDTO;
import br.com.gestao.condominio.comunicacao.application.dtos.ChamadoResponseDTO;
import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import br.com.gestao.condominio.comunicacao.infrastructure.repositories.ChamadoRepository;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IEspacosIntegrationService;
import br.com.gestao.condominio.core.interfaces.IIdentidadeIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;

@RestController
@RequestMapping("/chamados")
@RequiredArgsConstructor
public class EmitirChamadoController {

    private final UsuarioContext usuarioContext;
    private final IIdentidadeIntegrationService identidadeService;
    private final IEspacosIntegrationService espacosService;
    private final ChamadoRepository chamadoRepository;
    private final Clock clock;

    @PostMapping
    @PreAuthorize("hasRole('MORADOR')")
    @Transactional
    public ResponseEntity<ChamadoResponseDTO> emitir(@Valid @RequestBody ChamadoRequestDTO req) {
        var usuario = usuarioContext.obterUsuarioLogado();

        if (!identidadeService.buscarIdsUnidadesDoUsuario(usuario.id()).contains(req.unidadeId()))
            throw new RecursoNaoEncontradoException("Unidade não encontrada");

        UnidadeHabitacional unidade = espacosService.buscarUnidadePorId(req.unidadeId());

        if (unidade.getStatusAtividade() == StatusAtividade.INATIVO)
            throw new RegraDeNegocioException("A unidade informada não está ativa");

        Chamado chamado = Chamado.abrir(
                unidade,
                req.titulo().trim(),
                req.descricao().trim(),
                clock.instant());

        chamadoRepository.save(chamado);
        return ResponseEntity.status(HttpStatus.CREATED).body(ChamadoResponseDTO.de(chamado));
    }
}
