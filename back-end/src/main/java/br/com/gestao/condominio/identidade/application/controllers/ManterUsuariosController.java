package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.identidade.application.dtos.CadastrarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import br.com.gestao.condominio.identidade.infrastructure.specifications.UsuarioSpecifications;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class ManterUsuariosController {
    private static final Sort ORDEM_LISTAGEM = Sort.by("nomeCompleto");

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

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public List<UsuarioDTO> listarUsuarios(@RequestParam(required = false) String busca,
                                           @RequestParam(required = false) StatusUsuario status) {
        List<Specification<Usuario>> filtros = new ArrayList<>();
        if (busca != null && !busca.isBlank()) filtros.add(UsuarioSpecifications.nomeCompletoContem(busca));
        if (status != null) filtros.add(UsuarioSpecifications.comStatus(status));

        return usuarioRepository.findAll(Specification.allOf(filtros), ORDEM_LISTAGEM)
                .stream().map(UsuarioDTO::de).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public UsuarioDTO verDetalhes(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        return UsuarioDTO.de(usuario, usuario.getPapeis());
    }
}
