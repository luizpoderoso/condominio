package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarDadosCadastraisRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarDadosCadastraisViaAdminRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioResponseDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import io.jsonwebtoken.Claims;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;


@RestController
@RequestMapping("/perfil-usuario")
public class AtualizarDadosCadastraisController {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public AtualizarDadosCadastraisController(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder){
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    @PatchMapping("/meu-perfil")
    public ResponseEntity<UsuarioResponseDTO> atualizarDadosPerfil (@AuthenticationPrincipal Claims claims, @Valid @RequestBody AtualizarDadosCadastraisRequestDTO requestDTO){

        UUID id = UUID.fromString(claims.getSubject());
        Usuario usuario = usuarioRepository.findById(id).orElseThrow(()-> new RegraDeNegocioException("Usuário não encontrado"));

        if(!passwordEncoder.matches(requestDTO.senhaAtual(), usuario.getSenha())){
            throw new RegraDeNegocioException("A senha atual não confere");
        }

        String cpfNormalizado = normalizarCpf(requestDTO.cpf());
        String emailNormalizado = normalizarEmail(requestDTO.email());

        validarEmailECpf(id, emailNormalizado, cpfNormalizado);

        usuario.atualizarDadosCadastrais(requestDTO.nomeCompleto(), cpfNormalizado, requestDTO.dataNascimento());

        String senhaCriptografada = requestDTO.novaSenha() != null ? passwordEncoder.encode(requestDTO.novaSenha()) : null;

        usuario.atualizarCredenciais(emailNormalizado, senhaCriptografada);

        return ResponseEntity.ok(UsuarioResponseDTO.de(usuarioRepository.save(usuario)));
    }

    @Transactional
    @PatchMapping("/via-admin/{id}")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    public ResponseEntity<UsuarioResponseDTO> atualizarDadosPerfilViaAdmin (@PathVariable UUID id, @Valid @RequestBody AtualizarDadosCadastraisViaAdminRequestDTO requestDTO){

        Usuario usuario = usuarioRepository.findById(id).orElseThrow(()-> new RegraDeNegocioException("Usuário não encontrado"));

        String cpfNormalizado = normalizarCpf(requestDTO.cpf());
        String emailNormalizado = normalizarEmail(requestDTO.email());

        validarEmailECpf(id, emailNormalizado, cpfNormalizado);

        usuario.atualizarDadosCadastrais(requestDTO.nomeCompleto(), cpfNormalizado, requestDTO.dataNascimento());

        usuario.atualizarCredenciais(emailNormalizado, null);

        return ResponseEntity.ok(UsuarioResponseDTO.de(usuarioRepository.save(usuario)));
    }

    private String normalizarCpf(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    private String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private void validarEmailECpf(UUID id, String email, String cpf) {
        if (email != null && email.isEmpty()) {
            throw new RegraDeNegocioException("E-mail inválido.");
        }
        if (cpf != null && !cpf.matches("\\d{11}")) {
            throw new RegraDeNegocioException("CPF inválido.");
        }
        if (email != null && usuarioRepository.existsByEmailAndIdNot(email, id)) {
            throw new RegraDeNegocioException("Não foi possível atualizar os dados. Verifique as informações ou procure a administração.");
        }
        if (cpf != null && usuarioRepository.existsByCpfAndIdNot(cpf, id)) {
            throw new RegraDeNegocioException("Não foi possível atualizar os dados. Verifique as informações ou procure a administração.");
        }
    }
}
