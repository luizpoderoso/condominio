package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.identidade.application.dtos.IniciarSessaoRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.PreAutenticacaoDTO;
import br.com.gestao.condominio.identidade.application.dtos.SelecionarPapelRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.SessaoAutorizadaDTO;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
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
import java.util.List;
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

    /** Login — etapa 1: valida e-mail e senha e devolve um token de pré-autenticação*/
    @PostMapping("/login")
    @Transactional
    public ResponseEntity<PreAutenticacaoDTO> iniciarSessao(@Valid @RequestBody IniciarSessaoRequestDTO requestDto) {
        Usuario usuario = usuarioRepository.findByEmail(requestDto.email())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"));

        boolean credenciaisValidas = passwordEncoder.matches(requestDto.senha(), usuario.getSenha());
        if (!credenciaisValidas || usuario.getStatus() != StatusUsuario.ATIVO) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas");
        }

        List<Papel> papeis = usuario.getPapeis().stream()
                .map(PapelUsuario::getPapel)
                .sorted()
                .toList();

        if (papeis.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário sem papel atribuído");
        }

        return ResponseEntity.ok(new PreAutenticacaoDTO(jwtTokenProvider.gerarPreAuthToken(usuario), papeis));
    }

    /** Login — etapa 2: recebe o token e o papel, abre a sessão e devolve o token de acesso*/
    @PostMapping("/selecionar-papel")
    @Transactional
    public ResponseEntity<SessaoAutorizadaDTO> selecionarPapel(@Valid @RequestBody SelecionarPapelRequestDTO requestDto) {
        UUID idUsuario = jwtTokenProvider.validarPreAuthToken(requestDto.preAuthToken());

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .filter(encontrado -> encontrado.getStatus() == StatusUsuario.ATIVO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais inválidas"));

        // Recusa (403) se o papel escolhido não for do usuário
        String accessToken = jwtTokenProvider.gerarToken(usuario, requestDto.papel());

        sessaoRepository.revogarSessoesAtivasDoUsuario(usuario.getId(), Instant.now());

        String refreshToken = UUID.randomUUID().toString();
        sessaoRepository.save(new Sessao(usuario.getId(), refreshToken, requestDto.papel()));

        return ResponseEntity.ok(new SessaoAutorizadaDTO(accessToken, refreshToken, requestDto.papel().toString()));
    }
}
