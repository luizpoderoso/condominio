package br.com.gestao.condominio;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * O MockMvc não sobe um servidor de verdade, então ignora o {@code server.servlet.context-path}.
 * Esta configuração aplica o mesmo context-path (/api) a todas as requisições de teste,
 * para que os testes usem exatamente as URLs reais da API (ex.: /api/espacos).
 */
@TestConfiguration(proxyBeanMethods = false)
public class ContextPathMockMvcConfiguration {

    @Bean
    MockMvcBuilderCustomizer contextPathNasRequisicoes(@Value("${server.servlet.context-path}") String contextPath) {
        return builder -> builder.defaultRequest(get(contextPath).contextPath(contextPath));
    }
}
