package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.security.JwtTokenProvider;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.domain.mappers.PapelMapper;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import io.jsonwebtoken.Claims;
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
        Sessao sessao = sessaoRepository.findByToken(requestDTO.refreshToken())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sessão não foi encontrada."));

        if (!sessao.ehValida())
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sessão expirou! Autentique-se novamente.");

        Claims claims = jwtTokenProvider.obterTodosOsDadosDoToken(requestDTO.token());

        if (!jwtTokenProvider.ehTokenDeAcesso(claims))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token de acesso inválido.");

        UUID idUsuario = UUID.fromString(claims.getSubject());
        if (!idUsuario.equals(sessao.getIdUsuario()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token de acesso inválido.");

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        if (usuario.getStatus() == StatusUsuario.INATIVO)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário inativo não pode atualizar sessão.");

        sessaoRepository.revogarSessoesAtivasDoUsuario(sessao.getIdUsuario(), Instant.now());

        Papel papel = PapelMapper.de(claims.get("papel", String.class));

        String accessToken = jwtTokenProvider.gerarToken(usuario, papel);
        String refreshToken = UUID.randomUUID().toString();

        sessaoRepository.save(new Sessao(usuario.getId(), refreshToken, papel));

        return new SessaoAutorizadaDTO(accessToken, refreshToken, papel.toString());
    }
}
