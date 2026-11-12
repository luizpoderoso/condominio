package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.identidade.application.dtos.IniciarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.core.security.JwtTokenProvider;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class IniciarSessaoController {

    private final UsuarioRepository usuarioRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final SessaoRepository sessaoRepository;

    public IniciarSessaoController(
            UsuarioRepository usuarioRepository,
            JwtTokenProvider jwtTokenProvider,
            PasswordEncoder passwordEncoder,
            SessaoRepository sessaoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.jwtTokenProvider = jwtTokenProvider;
        this.passwordEncoder = passwordEncoder;
        this.sessaoRepository = sessaoRepository;
    }

    // Fluxo de Login
    @PostMapping("/login")
    @Transactional
    public ResponseEntity<SessaoAutorizadaDTO> iniciarSessao(@Valid @RequestBody IniciarSessaoRequestDTO requestDto) {
        Usuario usuario = usuarioRepository.findByEmail(requestDto.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"));

        boolean credenciaisValidas = passwordEncoder.matches(requestDto.senha(), usuario.getSenha());
        if (!credenciaisValidas || usuario.getStatus() != StatusUsuario.ATIVO) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
        }

        sessaoRepository.revogarSessoesAtivasDoUsuario(usuario.getId(), Instant.now());

        String accessToken = jwtTokenProvider.gerarToken(usuario, requestDto.papel());
        String refreshToken = UUID.randomUUID().toString();

        Sessao novaSessao = new Sessao(usuario.getId(), refreshToken);

        sessaoRepository.save(novaSessao);

        return ResponseEntity.ok(new SessaoAutorizadaDTO(accessToken, refreshToken, requestDto.papel().toString()));
    }
}