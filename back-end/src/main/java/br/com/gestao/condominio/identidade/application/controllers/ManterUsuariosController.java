package br.com.gestao.condominio.identidade.application.controllers;

import br.com.gestao.condominio.core.exception.ConflitoException;
import br.com.gestao.condominio.core.exception.RecursoNaoEncontradoException;
import br.com.gestao.condominio.core.exception.RegraDeNegocioException;
import br.com.gestao.condominio.core.interfaces.IFinancasIntegrationService;
import br.com.gestao.condominio.core.security.UsuarioContext;
import br.com.gestao.condominio.identidade.application.dtos.AtualizarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.CadastrarUsuarioRequestDTO;
import br.com.gestao.condominio.identidade.application.dtos.UsuarioDTO;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;
import br.com.gestao.condominio.identidade.infrastructure.repositories.SessaoRepository;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import br.com.gestao.condominio.identidade.infrastructure.specifications.UsuarioSpecifications;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class ManterUsuariosController {
    // O id desempata registros com os mesmos valores (ex.: usuários inativos anonimizados), deixando a paginação estável
    private static final Sort ORDEM_LISTAGEM = Sort.by("nomeCompleto", "id");

    private final UsuarioContext usuarioContext;
    private final UsuarioRepository usuarioRepository;
    private final SessaoRepository sessaoRepository;
    private final IFinancasIntegrationService financasIntegrationService;
    private final PasswordEncoder encoder;
    private final Clock clock;

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public ResponseEntity<UsuarioDTO> cadastrarUsuario(@Valid @RequestBody CadastrarUsuarioRequestDTO requestDTO) {
        boolean exists = usuarioRepository.existsByEmailOrCpf(requestDTO.email(), requestDTO.cpf());
        if (exists)
            throw new ConflitoException("O usuário já foi cadastrado.");

        Usuario usuario = new Usuario(
                requestDTO.nomeCompleto(),
                requestDTO.email(),
                requestDTO.cpf(),
                requestDTO.dataNascimento(),
                encoder.encode(requestDTO.senha()),
                LocalDate.now(clock));

        // Porteiros só criam moradores
        if (usuarioContext.obterUsuarioLogado().papel() == Papel.PORTEIRO) {
            usuario.adicionarPapel(Papel.MORADOR);
        }

        usuarioRepository.save(usuario);

        return ResponseEntity.status(HttpStatus.CREATED).body(UsuarioDTO.de(usuario));
    }

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public Page<UsuarioDTO> listarUsuarios(@RequestParam(required = false) String busca,
                                           @RequestParam(required = false) StatusUsuario status,
                                           @RequestParam(required = false) Papel papel,
                                           Pageable pageable) {
        List<Specification<Usuario>> filtros = new ArrayList<>();
        if (busca != null && !busca.isBlank()) filtros.add(UsuarioSpecifications.nomeCompletoContem(busca));
        if (status != null) filtros.add(UsuarioSpecifications.comStatus(status));
        if (papel != null) filtros.add(UsuarioSpecifications.comPapel(papel));

        if (usuarioContext.obterUsuarioLogado().papel() == Papel.PORTEIRO) {
            // Porteiros só podem listar moradores
            filtros.add(UsuarioSpecifications.comPapel(Papel.MORADOR));
        }

        // A ordenação é fixa: a enviada pelo cliente é ignorada
        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);
        return usuarioRepository.findAll(Specification.allOf(filtros), paginacao).map(UsuarioDTO::de);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public UsuarioDTO verDetalhes(@PathVariable UUID id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));

        boolean porteiroConsultandoNaoMorador =
                usuarioContext.obterUsuarioLogado().papel() == Papel.PORTEIRO
                        && usuario.getPapeis().stream()
                        .noneMatch(papelUsuario -> papelUsuario.getPapel() == Papel.MORADOR);

        if (porteiroConsultandoNaoMorador) {
            // Mesma resposta para não revelar se o usuário existe
            throw new RecursoNaoEncontradoException("Usuário não encontrado");
        }

        return UsuarioDTO.de(usuario, usuario.getPapeis(), usuario.getVinculos());
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMINISTRADOR')")
    public void inativarUsuario(@PathVariable UUID id) {
        Usuario usuario = encontrar(id);

        if (usuarioContext.obterUsuarioLogado().id().equals(usuario.getId()))
            throw new RegraDeNegocioException("O usuário não pode inativar a própria conta por essa rota.");

        usuario.inativar(financasIntegrationService.usuarioPossuiPendenciasFinanceiras(usuario));

        sessaoRepository.revogarSessoesAtivasDoUsuario(usuario.getId(), Instant.now());

        usuarioRepository.save(usuario);
    }

    @PatchMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('ADMINISTRADOR')")
    public ResponseEntity<UsuarioDTO> atualizarUsuario(
            @PathVariable UUID id,
            @Valid @RequestBody AtualizarUsuarioRequestDTO requestDTO) {
        Usuario usuario = encontrar(id);

        usuario.garantirQuePodeSerEditado();

        // Não pode atualizar os próprios dados por aqui
        if (usuario.getId().equals(usuarioContext.obterUsuarioLogado().id()))
            throw new RegraDeNegocioException("O usuário não pode editar os próprios dados por essa rota.");

        // Se nenhum campo for alterado
        if (requestDTO.nomeCompleto().isEmpty() && requestDTO.email().isEmpty()
                && requestDTO.cpf().isEmpty() && requestDTO.dataNascimento().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Pelo menos um campo do usuário deve ser alterado.");
        }

        // Alteração dos campos (se presentes e diferentes dos valores atuais)
        if (requestDTO.nomeCompleto().isPresent() && !requestDTO.nomeCompleto().get().equals(usuario.getNomeCompleto()))
            usuario.setNomeCompleto(requestDTO.nomeCompleto().get());

        if (requestDTO.dataNascimento().isPresent() && !requestDTO.dataNascimento().get().equals(usuario.getDataNascimento()))
            usuario.setDataNascimento(requestDTO.dataNascimento().get(), LocalDate.now(clock));

        if (requestDTO.email().isPresent() && !requestDTO.email().get().equals(usuario.getEmail())) {
            boolean exists = usuarioRepository.existsByEmail(requestDTO.email().get());
            if (exists)
                throw new ConflitoException("Já existe um usuário com esse email.");

            usuario.setEmail(requestDTO.email().get());
        }

        if (requestDTO.cpf().isPresent() && !requestDTO.cpf().get().equals(usuario.getCpf())) {
            boolean exists = usuarioRepository.existsByCpf(requestDTO.cpf().get());
            if (exists)
                throw new ConflitoException("Já existe um usuário com esse CPF.");

            usuario.setCpf(requestDTO.cpf().get());
        }

        usuarioRepository.save(usuario);

        return ResponseEntity.ok(UsuarioDTO.de(usuario));
    }

    private Usuario encontrar(UUID id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
    }
}
