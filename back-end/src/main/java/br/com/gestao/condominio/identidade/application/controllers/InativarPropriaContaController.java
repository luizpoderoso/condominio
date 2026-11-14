package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/auth")
public class InativarPropriaContaController {
    IFinancasIntegrationService financasIntegrationService;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioContext usuarioContext;

    public InativarPropriaContaController(SessaoRepository sessaoRepository, UsuarioRepository usuarioRepository, UsuarioContext usuarioContext, IFinancasIntegrationService financasIntegrationService) {
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioContext = usuarioContext;
        this.financasIntegrationService = financasIntegrationService;
    }

    @PostMapping("/inativar")
    @Transactional
    public void inativarConta() {
        Usuario usuario = usuarioRepository.findById(usuarioContext.obterUsuarioLogado().id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não foi encontrado"));

        // Redundante com Usuario.setStatus, mas evita consultar finanças e revogar sessões à toa
        if (usuario.getStatus() == StatusUsuario.INATIVO)
            throw new ConflitoException("Usuário já está inativo");

        boolean possuiPendencias = financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario);
        if (possuiPendencias)
            throw new RegraDeNegocioException("O usuário não pode inativar a conta se possuir pendências financeiras");

        // todo: decidir se usuário vinculado a unidades habitacionais pode ter a conta inativada

        sessaoRepository.revogarSessoesAtivasDoUsuario(usuario.getId(), Instant.now());

        // RF10: Restrição de Inativação do Administrador
        boolean ehAdmin = usuario.getPapeis().stream().anyMatch(papelUsuario -> papelUsuario.getPapel() == Papel.ADMINISTRADOR);
        if (ehAdmin) {
            Integer qtdDeAdminsAtivos = usuarioRepository.countByPapeisPapelAndStatus(Papel.ADMINISTRADOR, StatusUsuario.ATIVO);
            if (qtdDeAdminsAtivos == 1)
                throw new RegraDeNegocioException("O Administrador não pode inativar a própria conta se não houver outro administrador ativo no sistema.");
        }

        usuario.setStatus(StatusUsuario.INATIVO);

        usuarioRepository.save(usuario);
    }
}
