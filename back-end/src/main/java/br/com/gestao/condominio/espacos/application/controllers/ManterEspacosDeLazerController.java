package br.com.gestao.condominio.espacos.application.controllers;

import br.com.gestao.condominio.core.exceptions.ConflitoException;
import br.com.gestao.condominio.core.exceptions.RecursoNaoEncontradoException;
import br.com.gestao.condominio.espacos.application.dto.EspacoDeLazerDetalheDTO;
import br.com.gestao.condominio.espacos.application.dto.SalvarEspacoRequestDTO;
import br.com.gestao.condominio.espacos.application.dto.TurnoDisponibilidadeDTO;
import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer.DadosTurno;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusReserva;
import br.com.gestao.condominio.espacos.infrastructure.repositories.EspacoDeLazerRepository;
import br.com.gestao.condominio.espacos.infrastructure.repositories.ReservaRepository;
import br.com.gestao.condominio.espacos.infrastructure.specifications.EspacoDeLazerSpecifications;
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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manter Espaços de Lazer: gravação, edição, alteração de status e consulta.
 * Morador e Porteiro apenas consultam; Síndico e Administrador também gerenciam.
 */
@RestController
@RequestMapping("/espacos/espacos-de-lazer")
@RequiredArgsConstructor
public class ManterEspacosDeLazerController {

    // O id desempata registros com os mesmos valores (ex.: usuários inativos anonimizados), deixando a paginação estável
    private static final Sort ORDEM_LISTAGEM = Sort.by("nome", "id");

    private final EspacoDeLazerRepository espacoRepo;
    private final ReservaRepository reservaRepo;
    private final Clock clock;

    @GetMapping
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('MORADOR','PORTEIRO','SINDICO','ADMINISTRADOR')")
    public Page<EspacoDeLazerDetalheDTO> listar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) StatusAtividade status,
            Pageable pageable) {

        List<Specification<EspacoDeLazer>> filtros = new ArrayList<>();
        if (busca != null && !busca.isBlank()) filtros.add(EspacoDeLazerSpecifications.nomeContem(busca));
        if (status != null) filtros.add(EspacoDeLazerSpecifications.comStatus(status));

        // A ordenação é fixa: a enviada pelo cliente é ignorada
        Pageable paginacao = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDEM_LISTAGEM);
        return espacoRepo.findAll(Specification.allOf(filtros), paginacao).map(EspacoDeLazerDetalheDTO::de);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('MORADOR','PORTEIRO','SINDICO','ADMINISTRADOR')")
    public EspacoDeLazerDetalheDTO detalhar(@PathVariable UUID id) {
        return EspacoDeLazerDetalheDTO.de(buscar(id));
    }

    // Disponibilidade dos turnos na data: um turno está ocupado se tiver reserva ATIVA nesse dia
    @GetMapping("/{id}/disponibilidade")
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('MORADOR','PORTEIRO','SINDICO','ADMINISTRADOR')")
    public List<TurnoDisponibilidadeDTO> consultarDisponibilidade(@PathVariable UUID id, @RequestParam LocalDate data) {
        EspacoDeLazer espaco = buscar(id);

        Set<UUID> turnosOcupados = reservaRepo.findByEspacoIdAndDataReservaAndStatus(id, data, StatusReserva.ATIVA).stream()
                .map(reserva -> reserva.getTurno().getId())
                .collect(Collectors.toSet());

        return espaco.getTurnosOrdenados().stream()
                .map(turno -> new TurnoDisponibilidadeDTO(turno.getId(), turno.getHorarioInicio(), turno.getHorarioTermino(),
                        !turnosOcupados.contains(turno.getId())))
                .toList();
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public ResponseEntity<EspacoDeLazerDetalheDTO> cadastrar(@Valid @RequestBody SalvarEspacoRequestDTO req) {
        String nome = req.nome().trim();
        if (espacoRepo.existsByNomeIgnoreCase(nome))
            throw new ConflitoException("Já existe um espaço de lazer com este nome");

        EspacoDeLazer espaco = espacoRepo.save(EspacoDeLazer.cadastrar(nome, req.capacidadeMaxima(), turnos(req)));
        return ResponseEntity.status(HttpStatus.CREATED).body(EspacoDeLazerDetalheDTO.de(espaco));
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public EspacoDeLazerDetalheDTO editar(@PathVariable UUID id, @Valid @RequestBody SalvarEspacoRequestDTO req) {
        EspacoDeLazer espaco = buscar(id);

        String nome = req.nome().trim();
        if (espacoRepo.existsByNomeIgnoreCaseAndIdNot(nome, id))
            throw new ConflitoException("Já existe um espaço de lazer com este nome");

        espaco.atualizar(nome, req.capacidadeMaxima(), turnos(req), reservaRepo::existsByTurnoId);
        // flush para os turnos novos receberem id antes de montar a resposta
        return EspacoDeLazerDetalheDTO.de(espacoRepo.saveAndFlush(espaco));
    }

    @PostMapping("/{id}/ativacao")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public EspacoDeLazerDetalheDTO ativar(@PathVariable UUID id) {
        EspacoDeLazer espaco = buscar(id);
        espaco.ativar();
        return EspacoDeLazerDetalheDTO.de(espaco);
    }

    @PostMapping("/{id}/inativacao")
    @Transactional
    @PreAuthorize("hasAnyRole('SINDICO','ADMINISTRADOR')")
    public EspacoDeLazerDetalheDTO inativar(@PathVariable UUID id) {
        EspacoDeLazer espaco = buscar(id);
        espaco.inativar(reservaRepo.existsByEspacoIdAndStatusAndDataReservaGreaterThanEqual(
                id, StatusReserva.ATIVA, LocalDate.now(clock)));
        return EspacoDeLazerDetalheDTO.de(espaco);
    }

    private EspacoDeLazer buscar(UUID id) {
        return espacoRepo.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Espaço de lazer não encontrado"));
    }

    private static List<DadosTurno> turnos(SalvarEspacoRequestDTO req) {
        return req.turnos().stream()
                .map(turno -> new DadosTurno(turno.id(), turno.horarioInicio(), turno.horarioTermino()))
                .toList();
    }
}
