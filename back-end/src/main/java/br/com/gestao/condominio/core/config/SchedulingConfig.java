package br.com.gestao.condominio.core.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

//Notações para habilitar as tarefas de agendamento, procura métodos com a notação @Scheduled no código.
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
