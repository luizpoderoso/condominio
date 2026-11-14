package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.identidade.application.dtos.CadastrarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class ManterUsuariosController {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder encoder;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public ResponseEntity<UsuarioDTO> cadastrarUsuario(@Valid @RequestBody CadastrarUsuarioRequestDTO requestDTO){
        boolean exists = usuarioRepository.existsByEmailOrCpf(requestDTO.email(), requestDTO.cpf());
        if (exists)
            throw new ConflitoException("O usuário já foi cadastrado.");

        Usuario usuario = new Usuario(
                requestDTO.nomeCompleto(),
                requestDTO.email(),
                requestDTO.cpf(),
                requestDTO.dataNascimento(),
                encoder.encode(requestDTO.senha()));

        usuarioRepository.save(usuario);

        return ResponseEntity.status(HttpStatus.CREATED).body(UsuarioDTO.de(usuario));
    }
}
