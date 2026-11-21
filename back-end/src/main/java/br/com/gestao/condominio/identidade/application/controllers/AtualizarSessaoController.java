package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.security.JwtTokenProvider;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AtualizarSessaoController {
    private final UsuarioRepository usuarioRepository;
    private final SessaoRepository sessaoRepository;
    private final JwtTokenProvider jwtTokenProvider;

    @PostMapping("/atualizar")
    @Transactional
    public SessaoAutorizadaDTO atualizarSessao(@RequestBody @Valid AtualizarSessaoRequestDTO requestDTO) {
        // Nesse caso é 401 mesmo porque é a sessão do usuário
        Sessao sessao = sessaoRepository.findByToken(requestDTO.refreshToken())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida. Autentique-se novamente."));

        if (!sessao.ehValida())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida. Autentique-se novamente.");

        Usuario usuario = usuarioRepository.findById(sessao.getIdUsuario())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida. Autentique-se novamente."));

        if (usuario.getStatus() == StatusUsuario.INATIVO)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão inválida. Autentique-se novamente.");

        Papel papel = sessao.getPapel();

        sessaoRepository.revogarSessoesAtivasDoUsuario(sessao.getIdUsuario(), Instant.now());

        String accessToken = jwtTokenProvider.gerarToken(usuario, papel);
        String refreshToken = UUID.randomUUID().toString();

        sessaoRepository.save(new Sessao(usuario.getId(), refreshToken, papel));

        return new SessaoAutorizadaDTO(accessToken, refreshToken, papel.toString());
    }
}
