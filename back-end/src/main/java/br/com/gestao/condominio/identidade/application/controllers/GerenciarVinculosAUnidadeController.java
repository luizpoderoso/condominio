package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.EspacosIntegrationService;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.identidade.application.dtos.AdicionarVinculoHabitacionalDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/vinculos")
@RequiredArgsConstructor
public class GerenciarVinculosAUnidadeController {
    private final UsuarioRepository usuarioRepository;
    private final EspacosIntegrationService espacosIntegrationService;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO', 'SINDICO', 'ADMINISTRADOR')")
    public void adicionarVinculo(@RequestBody @Valid AdicionarVinculoHabitacionalDTO requestDTO) {
        Usuario usuario = usuarioRepository.findById(requestDTO.idUsuario())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        // A unidade precisa existir e estar ativa: não basta o front-end esconder as inativas
        UnidadeHabitacional unidade = espacosIntegrationService.buscarUnidadePorId(requestDTO.idUnidade());
        if (!unidade.estaAtiva())
            throw new RegraDeNegocioException("Não é possível vincular um morador a uma unidade habitacional inativa.");

        usuario.adicionarVinculo(unidade.getId());
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO', 'SINDICO', 'ADMINISTRADOR')")
    public void removerVinculo(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findByVinculosId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado."));

        UUID idUnidade = usuario.getVinculos().stream()
                .filter(vinculo -> vinculo.getId().equals(id))
                .findFirst()
                .map(VinculoHabitacional::getIdUnidade)
                .orElseThrow(() -> new RecursoNaoEncontradoException("O vínculo não foi encontrado."));
        UnidadeHabitacional unidade = espacosIntegrationService.buscarUnidadePorId(idUnidade);

        usuario.removerVinculo(id, unidade.estaInadimplente());
        usuarioRepository.save(usuario);
    }
}
