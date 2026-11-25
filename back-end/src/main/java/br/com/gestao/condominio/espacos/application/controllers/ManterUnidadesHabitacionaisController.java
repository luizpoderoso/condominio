package br.com.gestao.condominio.espacos.application.controllers;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.espacos.application.dto.CadastrarUnidadeRequestDTO;
import br.com.gestao.condominio.espacos.application.dto.UnidadeHabitacionalDetalheDTO;
import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusReserva;
import br.com.gestao.condominio.espacos.infrastructure.repositories.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.repositories.UnidadeHabitacionalRepository;
import br.com.gestao.condominio.espacos.infrastructure.specifications.UnidadeHabitacionalSpecifications;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Manter Unidades Habitacionais: gravação, ativação/inativação e consulta.
 * Síndico e Administrador consultam e gerenciam; o Porteiro apenas consulta
 * (Visualizar Unidades Habitacionais).
 */
@RestController
@RequestMapping("/espacos/unidades")
@RequiredArgsConstructor
public class ManterUnidadesHabitacionaisController {

    // O id desempata registros com os mesmos valores (ex.: usuários inativos anonimizados), deixando a paginação estável
    private static final Sort ORDEM_LISTAGEM = Sort.by("bloco", "nome", "id");

    private final UnidadeHabitacionalRepository unidadeRepo;
    private final ReservaRepository reservaRepo;
    private final Clock clock;

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public Page<UnidadeHabitacionalDetalheDTO> listar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) StatusAtividade status,
            Pageable pageable) {

        List<Specification<UnidadeHabitacional>> filtros = new ArrayList<>();
        if (busca != null && !busca.isBlank()) filtros.add(UnidadeHabitacionalSpecifications.nomeOuBlocoContem(busca));
        if (status != null) filtros.add(UnidadeHabitacionalSpecifications.comStatus(status));

        // A ordenação é fixa: a enviada pelo cliente é ignorada
        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);
        return unidadeRepo.findAll(Specification.allOf(filtros), paginacao).map(UnidadeHabitacionalDetalheDTO::de);
    }

    // Opções para os campos de escolha de unidade das outras telas (vínculos, encomendas, visitas, reservas):
    // devolve todas as unidades de uma vez, pois um campo de escolha não tem como navegar entre páginas
    @GetMapping("/opcoes")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public List<UnidadeHabitacionalDetalheDTO> listarOpcoes(@RequestParam(required = false) StatusAtividade status) {
        List<Specification<UnidadeHabitacional>> filtros = new ArrayList<>();
        if (status != null) filtros.add(UnidadeHabitacionalSpecifications.comStatus(status));

        return unidadeRepo.findAll(Specification.allOf(filtros), ORDEM_LISTAGEM).stream()
                .map(UnidadeHabitacionalDetalheDTO::de)
                .toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('PORTEIRO','SINDICO','ADMINISTRADOR')")
    public UnidadeHabitacionalDetalheDTO detalhar(@PathVariable UUID id) {
        return UnidadeHabitacionalDetalheDTO.de(buscar(id));
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public ResponseEntity<UnidadeHabitacionalDetalheDTO> cadastrar(@Valid @RequestBody CadastrarUnidadeRequestDTO req) {
        String nome = req.nome().trim();
        String bloco = req.bloco().trim();

        if (unidadeRepo.existsByNomeIgnoreCaseAndBlocoIgnoreCase(nome, bloco))
            throw new ConflitoException("Já existe uma unidade habitacional com este nome neste bloco");

        UnidadeHabitacional unidade = unidadeRepo.save(UnidadeHabitacional.cadastrar(nome, bloco));
        return ResponseEntity.status(HttpStatus.CREATED).body(UnidadeHabitacionalDetalheDTO.de(unidade));
    }

    @PostMapping("/{id}/ativacao")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public UnidadeHabitacionalDetalheDTO ativar(@PathVariable UUID id) {
        UnidadeHabitacional unidade = buscar(id);
        unidade.ativar();
        return UnidadeHabitacionalDetalheDTO.de(unidade);
    }

    @PostMapping("/{id}/inativacao")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public UnidadeHabitacionalDetalheDTO inativar(@PathVariable UUID id) {
        UnidadeHabitacional unidade = buscar(id);
        unidade.inativar(reservaRepo.existsByUnidadeIdAndStatusAndDataReservaGreaterThanEqual(
                id, StatusReserva.ATIVA, LocalDate.now(clock)));
        return UnidadeHabitacionalDetalheDTO.de(unidade);
    }

    private UnidadeHabitacional buscar(UUID id) {
        return unidadeRepo.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade habitacional não encontrada"));
    }
}
