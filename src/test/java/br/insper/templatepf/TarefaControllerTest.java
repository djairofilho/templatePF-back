package br.insper.templatepf;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TarefaControllerTest {
    private static final String ROTA = "/tarefa";
    private static final String DADOS = """
            {"titulo":"Revisar entrega","descricao":"Conferir os testes.","prioridade":"ALTA"}
            """;
    private static RSAKey chave;
    private static HttpServer servidor;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TarefaRepository repository;

    @DynamicPropertySource
    static void configurarJwtEBanco(DynamicPropertyRegistry properties) throws JOSEException, IOException {
        chave = new RSAKeyGenerator(2048).keyID("teste").generate();
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/jwks", exchange -> {
            byte[] json = new JWKSet(chave.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, json.length);
            try (var body = exchange.getResponseBody()) {
                body.write(json);
            }
        });
        servidor.start();
        properties.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri",
                () -> "http://127.0.0.1:" + servidor.getAddress().getPort() + "/jwks");
        properties.add("spring.security.oauth2.resourceserver.jwt.issuer-uri", () -> "https://teste.auth0.com/");
        properties.add("spring.security.oauth2.resourceserver.jwt.audiences", () -> "https://templatepf-api");
        var ambiente = System.getenv();
        properties.add("spring.datasource.url",
                () -> ambiente.getOrDefault("TEST_POSTGRES_URL", "jdbc:h2:mem:tarefas;DB_CLOSE_DELAY=-1"));
        properties.add("spring.datasource.username", () -> ambiente.getOrDefault("TEST_POSTGRES_USER", "sa"));
        properties.add("spring.datasource.password", () -> ambiente.getOrDefault("TEST_POSTGRES_PASSWORD", ""));
    }

    @AfterAll
    static void pararServidor() {
        servidor.stop(0);
    }

    @BeforeEach
    void limparBanco() {
        repository.deleteAll();
    }

    @Test
    void criaListaEExcluiTarefa() throws Exception {
        String authorization = token(claims());
        String dados = DADOS.replace("{", "{\"id\":123,\"emailCriador\":\"outro@exemplo.com\",");
        mvc.perform(post(ROTA).header("Authorization", authorization).contentType(APPLICATION_JSON).content(dados))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.titulo").value("Revisar entrega"))
                .andExpect(jsonPath("$.descricao").value("Conferir os testes."))
                .andExpect(jsonPath("$.prioridade").value("ALTA"))
                .andExpect(jsonPath("$.emailCriador").value("criador@exemplo.com"));

        var tarefa = repository.findAll().getFirst();
        assertThat(tarefa.getId()).isNotEqualTo(123L);
        mvc.perform(get(ROTA).header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].titulo").value("Revisar entrega"));
        mvc.perform(delete(ROTA).param("id", tarefa.getId().toString()).header("Authorization", authorization))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(get(ROTA).header("Authorization", authorization))
                .andExpect(content().json("[]"));
        mvc.perform(delete(ROTA).param("id", tarefa.getId().toString()).header("Authorization", authorization))
                .andExpect(status().isNotFound());
    }

    @Test
    void rotasExigemTokenDeUsuario() throws Exception {
        mvc.perform(get(ROTA)).andExpect(status().isUnauthorized());
        mvc.perform(post(ROTA).contentType(APPLICATION_JSON).content(DADOS))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete(ROTA).param("id", "1")).andExpect(status().isUnauthorized());
        mvc.perform(get(ROTA).header("Authorization", "Bearer invalido")).andExpect(status().isUnauthorized());
        mvc.perform(get(ROTA).header("Authorization", token(claims().claim(SecurityConfig.CLAIM_EMAIL, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejeitaEmissorAudienciaEValidadeIncorretos() throws Exception {
        for (var dados : List.of(
                claims().issuer("https://outro.auth0.com/"),
                claims().audience("outra-api"),
                claims().expirationTime(Date.from(Instant.now().minusSeconds(120))))) {
            mvc.perform(get(ROTA).header("Authorization", token(dados))).andExpect(status().isUnauthorized());
        }
    }

    @Test
    void rejeitaAssinaturaIncorreta() throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(), claims().build());
        jwt.sign(new RSASSASigner(new RSAKeyGenerator(2048).generate()));
        mvc.perform(get(ROTA).header("Authorization", "Bearer " + jwt.serialize()))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"titulo\":\"  \",\"descricao\":\"Texto\",\"prioridade\":\"BAIXA\"}",
            "{\"titulo\":\"Teste\",\"descricao\":\"\",\"prioridade\":\"ALTA\"}",
            "{\"titulo\":\"Teste\",\"descricao\":\"Texto\",\"prioridade\":\"URGENTE\"}",
            "{\"titulo\":\"Teste\",\"descricao\":\"Texto\",\"prioridade\":1}",
            "{\"titulo\":\"Teste\",\"descricao\":\"Texto\"}"
    })
    void rejeitaDadosInvalidos(String json) throws Exception {
        mvc.perform(post(ROTA).header("Authorization", token(claims())).contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
        assertThat(repository.count()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0", "-1", "abc"})
    void rejeitaIdInvalidoOuAusente(String id) throws Exception {
        mvc.perform(delete(ROTA).param("id", id).header("Authorization", token(claims())))
                .andExpect(status().isBadRequest());
    }

    private static JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder()
                .issuer("https://teste.auth0.com/")
                .subject("auth0|teste")
                .audience("https://templatepf-api")
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim(SecurityConfig.CLAIM_EMAIL, "criador@exemplo.com");
    }

    private static String token(JWTClaimsSet.Builder claims) throws JOSEException {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(), claims.build());
        jwt.sign(new RSASSASigner(chave));
        return "Bearer " + jwt.serialize();
    }
}
