package br.com.gestao.condominio.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Relógio da aplicação no fuso do condomínio.
 * Regras que dependem de "hoje" usam LocalDate.now(clock): sem o clock, vale o fuso da JVM.
 */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock(@Value("${app.zona-horaria}") String zonaHoraria) {
        return Clock.system(ZoneId.of(zonaHoraria));
    }

    /** Faz @Past, @FutureOrPresent e afins usarem o mesmo relógio. */
    @Bean
    ValidationConfigurationCustomizer relogioDaValidacao(Clock clock) {
        return configuracao -> configuracao.clockProvider(() -> clock);
    }
}
