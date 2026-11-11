package br.com.gestao.condominio.core.config;

import br.com.gestao.condominio.identidade.domain.entities.PapelUsuario;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import br.com.gestao.condominio.identidade.domain.enums.Papel;
import br.com.gestao.condominio.identidade.infrastructure.repositories.UsuarioRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;

@Configuration
@Profile("!prod") // significa: rode em qualquer perfil, EXCETO em produção
public class DatabaseSeederConfig {
    @Bean
    CommandLineRunner initDatabase(UsuarioRepository repository, PasswordEncoder encoder) {
        return args -> {
            String emailAdmin = "admin@cond.com.br";

            if (repository.findByEmail(emailAdmin).isEmpty()) {
                Usuario admin = new Usuario(
                        "Administrador do Sistema",
                        emailAdmin,
                        "00000000000",
                        LocalDate.of(1980, 1, 1),
                        encoder.encode("admin123"));

                // cria o papel
                PapelUsuario papelAdmin = new PapelUsuario(Papel.ADMINISTRADOR);

                // salva usando a raiz de agregação
                admin.getPapeis().add(papelAdmin);
                repository.save(admin);

                System.out.println("✅ SEEDER: Usuário Admin criado! (Login: " + emailAdmin + " | Senha: admin123)");
            } else {
                System.out.println("✅ SEEDER: Usuário Admin já estava presente no banco de dados.");
            }
        };
    }
}