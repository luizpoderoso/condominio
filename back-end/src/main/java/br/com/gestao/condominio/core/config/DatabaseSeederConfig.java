package br.com.gestao.condominio.core.config;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.identidade.domain.entities.VinculoHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.espacos.domain.enums.StatusInadimplencia;
import br.com.gestao.condominio.espacos.infrastructure.repositories.UnidadeHabitacionalRepository;
import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDate;

@Configuration
@Profile("!prod") // significa: rode em qualquer perfil, EXCETO em produção
public class DatabaseSeederConfig {
    @Bean
    CommandLineRunner initDatabase(
            UsuarioRepository usuarioRepository,
            UnidadeHabitacionalRepository unidadeRepository,
            PasswordEncoder encoder,
            TransactionTemplate transacao,
            Clock clock) {
        // Tudo numa transação: as entidades buscadas continuam ligadas à sessão,
        // e as listas carregadas sob demanda (papéis, vínculos) podem ser lidas e alteradas
        return args -> transacao.executeWithoutResult(status -> {
            String emailAdmin = "admin@cond.com.br";

            Usuario admin = usuarioRepository.findByEmail(emailAdmin).orElseGet(() -> {
                Usuario novoAdmin = new Usuario(
                        "Administrador do Sistema",
                        emailAdmin,
                        "00000000000",
                        LocalDate.of(1980, 1, 1),
                        encoder.encode("admin123"),
                        LocalDate.now(clock));
                return usuarioRepository.save(novoAdmin);
            });

            for (Papel papel : Papel.values()) {
                if (admin.getPapeis().stream().noneMatch(papelUsuario -> papelUsuario.getPapel() == papel)) {
                    admin.getPapeis().add(new PapelUsuario(papel));
                }
            }
            usuarioRepository.save(admin);

            UnidadeHabitacional unidade = unidadeRepository.findAll().stream()
                    .filter(candidata -> candidata.getNome().equals("101") && candidata.getBloco().equals("A"))
                    .findFirst()
                    .orElseGet(() -> {
                        UnidadeHabitacional novaUnidade = new UnidadeHabitacional();
                        novaUnidade.setNome("101");
                        novaUnidade.setBloco("A");
                        novaUnidade.setStatusAtividade(StatusAtividade.ATIVO);
                        novaUnidade.setStatusInadimplencia(StatusInadimplencia.ADIMPLENTE);
                        return unidadeRepository.save(novaUnidade);
                    });

            if (unidade.getStatusAtividade() != StatusAtividade.ATIVO) {
                unidade.setStatusAtividade(StatusAtividade.ATIVO);
                unidadeRepository.save(unidade);
            }

            if (!unidadeRepository.existsByIdAndVinculos_Usuario_Id(unidade.getId(), admin.getId())) {
                VinculoHabitacional vinculo = new VinculoHabitacional();
                vinculo.setIdUsuario(admin.getId());
                vinculo.setIdUnidade(unidade.getId());
                unidade.getVinculos().add(vinculo);
                unidadeRepository.save(unidade);
            }

            System.out.println("✅ SEEDER: Usuário de teste disponível! (Login: " + emailAdmin + " | Senha: admin123)");
        });
    }
}