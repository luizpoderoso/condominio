package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exceptions.RegraDeNegocioException;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarDadosCadastraisRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioResponseDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;


@RestController
@RequestMapping("/perfil-usuario")
public class AtualizarDadosCadastraisController {
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioContext usuarioContext;
    private final Clock clock;

    public AtualizarDadosCadastraisController(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder, UsuarioContext usuarioContext, Clock clock){
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioContext = usuarioContext;
        this.clock = clock;
    }

    @Transactional
    @PatchMapping("/meu-perfil")
    public ResponseEntity<UsuarioResponseDTO> atualizarDadosPerfil(@Valid @RequestBody AtualizarDadosCadastraisRequestDTO requestDTO){

        UUID id = usuarioContext.obterUsuarioLogado().id();
        Usuario usuario = usuarioRepository.findById(id).orElseThrow(()-> new RecursoNaoEncontradoException("Usuário não encontrado"));

        if(!passwordEncoder.matches(requestDTO.senhaAtual(), usuario.getSenha())){
            throw new RegraDeNegocioException("A senha atual não confere");
        }

        String cpfNormalizado = normalizarCpf(requestDTO.cpf());
        String emailNormalizado = normalizarEmail(requestDTO.email());

        validarEmailECpf(id, emailNormalizado, cpfNormalizado);

        usuario.atualizarDadosCadastrais(requestDTO.nomeCompleto(), cpfNormalizado, requestDTO.dataNascimento(), LocalDate.now(clock));

        String senhaCriptografada = requestDTO.novaSenha() != null ? passwordEncoder.encode(requestDTO.novaSenha()) : null;

        usuario.atualizarCredenciais(emailNormalizado, senhaCriptografada);

        return ResponseEntity.ok(UsuarioResponseDTO.de(usuarioRepository.save(usuario)));
    }

    private String normalizarCpf(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    private String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private void validarEmailECpf(UUID id, String email, String cpf) {
        // O formato do e-mail e do CPF já é validado no DTO (@Email, @Pattern e @CPF); aqui fica só a unicidade
        if (email != null && usuarioRepository.existsByEmailAndIdNot(email, id)) {
            throw new RegraDeNegocioException("Não foi possível atualizar os dados. Verifique as informações ou procure a administração.");
        }
        if (cpf != null && usuarioRepository.existsByCpfAndIdNot(cpf, id)) {
            throw new RegraDeNegocioException("Não foi possível atualizar os dados. Verifique as informações ou procure a administração.");
        }
    }
}
