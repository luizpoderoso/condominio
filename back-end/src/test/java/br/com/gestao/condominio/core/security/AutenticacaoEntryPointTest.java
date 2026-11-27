package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.AutenticacaoDeTeste;
import br.com.gestao.condominio.ContextPathMockMvcConfiguration;
import br.com.gestao.condominio.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Resposta 401 de uma rota protegida, conforme o motivo da falta de autenticação. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContextPathMockMvcConfiguration.class, AutenticacaoDeTeste.class})
class AutenticacaoEntryPointTest {

    private static final String ROTA_PROTEGIDA = "/api/espacos-de-lazer/ativos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AutenticacaoDeTeste autenticacao;

    @Test
    void tokenExpiradoResponde401DizendoQueASessaoExpirou() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA).with(autenticacao.comTokenExpirado(UUID.randomUUID(), "MORADOR")))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value(AutenticacaoEntryPoint.MENSAGEM_EXPIRADO))
                .andExpect(header().string("WWW-Authenticate", containsString("error=\"invalid_token\"")));
    }

    @Test
    void tokenMalformadoResponde401DizendoQueOTokenEhInvalido() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA).with(autenticacao.comToken("token-falso")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(AutenticacaoEntryPoint.MENSAGEM_INVALIDO))
                .andExpect(header().string("WWW-Authenticate", containsString("error=\"invalid_token\"")));
    }

    @Test
    void semTokenResponde401PedindoAutenticacao() throws Exception {
        mockMvc.perform(get(ROTA_PROTEGIDA))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value(AutenticacaoEntryPoint.MENSAGEM_SEM_TOKEN))
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void tokenExpiradoNaoAtrapalhaRotaPublica() throws Exception {
        // O front pode mandar um token velho no login; a rota pública não deve recusar por isso
        mockMvc.perform(get("/api/v3/api-docs").with(autenticacao.comTokenExpirado(UUID.randomUUID(), "MORADOR")))
                .andExpect(status().isOk());
    }
}
