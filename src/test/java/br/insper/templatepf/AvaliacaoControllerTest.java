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

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:avaliacoes;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class AvaliacaoControllerTest {
    private static RSAKey chave;
    private static HttpServer servidor;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AvaliacaoRepository repository;

    // A chave e o servidor de JWKS existem somente nos testes.
    @DynamicPropertySource
    static void configurarJwt(DynamicPropertyRegistry properties) throws JOSEException, IOException {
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
    }

    @AfterAll
    static void pararServidor() {
        servidor.stop(0);
    }

    @BeforeEach
    void limparBanco() {
        repository.deleteAll();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "USER"})
    void adminEUserPodemListar(String papel) throws Exception {
        mvc.perform(get("/avaliacoes").header("Authorization", token(claims(papel))))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 10})
    void adminCadastraNotasNosLimites(int nota) throws Exception {
        mvc.perform(post("/avaliacoes").header("Authorization", token(claims("ADMIN")))
                        .contentType(APPLICATION_JSON).content(dados(nota)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.emailAvaliador").value("admin@empresa.com"))
                .andExpect(jsonPath("$.emailAvaliado").value("pessoa@empresa.com"))
                .andExpect(jsonPath("$.comentarios").value("Boa comunicação."))
                .andExpect(jsonPath("$.nota").value(nota))
                .andExpect(jsonPath("$.dataAvaliacao").isNotEmpty());

        assertThat(repository.count()).isEqualTo(1);
        mvc.perform(get("/avaliacoes").header("Authorization", token(claims("USER"))))
                .andExpect(jsonPath("$[0].nota").value(nota));
    }

    @Test
    void listaMaisRecentesPrimeiro() throws Exception {
        repository.saveAndFlush(new Avaliacao("admin@empresa.com", "a@empresa.com", "Primeira", 7));
        repository.saveAndFlush(new Avaliacao("admin@empresa.com", "b@empresa.com", "Segunda", 8));

        mvc.perform(get("/avaliacoes").header("Authorization", token(claims("USER"))))
                .andExpect(jsonPath("$[0].comentarios").value("Segunda"))
                .andExpect(jsonPath("$[1].comentarios").value("Primeira"));
    }

    @Test
    void userNaoPodeCadastrar() throws Exception {
        mvc.perform(post("/avaliacoes").header("Authorization", token(claims("USER")))
                        .contentType(APPLICATION_JSON).content(dados(8)))
                .andExpect(status().isForbidden());
        assertThat(repository.count()).isZero();
    }

    @Test
    void tokenSemPapelNaoPodeListar() throws Exception {
        mvc.perform(get("/avaliacoes").header("Authorization",
                        token(claims("USER").claim("https://templatepf.local/roles", List.of()))))
                .andExpect(status().isForbidden());
    }

    @Test
    void emailDoAvaliadorNaoPodeVirDoCorpo() throws Exception {
        String json = dados(8).replace("{", "{\"emailAvaliador\":\"outra@empresa.com\",");
        mvc.perform(post("/avaliacoes").header("Authorization", token(claims("ADMIN")))
                        .contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailAvaliador").value("admin@empresa.com"));
    }

    @Test
    void ignoraCamposDoServidorSemSobrescreverAvaliacaoExistente() throws Exception {
        var existente = repository.saveAndFlush(
                new Avaliacao("original@empresa.com", "a@empresa.com", "Original", 7));
        Instant antes = Instant.now();
        String json = """
                {"id":%d,"emailAvaliador":"outra@empresa.com","dataAvaliacao":"2000-01-01T00:00:00Z",
                 "emailAvaliado":"pessoa@empresa.com","comentarios":"Nova avaliação","nota":8}
                """.formatted(existente.getId());

        mvc.perform(post("/avaliacoes").header("Authorization", token(claims("ADMIN")))
                        .contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.emailAvaliador").value("admin@empresa.com"));

        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findById(existente.getId()).orElseThrow().getComentarios()).isEqualTo("Original");
        var nova = repository.findAll().stream()
                .filter(avaliacao -> !avaliacao.getId().equals(existente.getId()))
                .findFirst().orElseThrow();
        assertThat(nova.getDataAvaliacao()).isAfterOrEqualTo(antes);
    }

    @Test
    void tokenSemEmailNaoPodeCadastrar() throws Exception {
        mvc.perform(post("/avaliacoes").header("Authorization",
                        token(claims("ADMIN").claim("https://templatepf.local/email", null)))
                        .contentType(APPLICATION_JSON).content(dados(8)))
                .andExpect(status().isForbidden());
        assertThat(repository.count()).isZero();
    }

    @Test
    void rotasExigemToken() throws Exception {
        mvc.perform(get("/avaliacoes")).andExpect(status().isUnauthorized());
        mvc.perform(post("/avaliacoes").contentType(APPLICATION_JSON).content(dados(8)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/avaliacoes").header("Authorization", "Bearer invalido"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejeitaEmissorAudienciaEValidadeIncorretos() throws Exception {
        for (var dados : List.of(
                claims("ADMIN").issuer("https://outro.auth0.com/"),
                claims("ADMIN").audience("outra-api"),
                claims("ADMIN").expirationTime(Date.from(Instant.now().minusSeconds(120))))) {
            mvc.perform(get("/avaliacoes").header("Authorization", token(dados)))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void rejeitaAssinaturaIncorreta() throws Exception {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(),
                claims("ADMIN").build());
        jwt.sign(new RSASSASigner(new RSAKeyGenerator(2048).generate()));
        mvc.perform(get("/avaliacoes").header("Authorization", "Bearer " + jwt.serialize()))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"emailAvaliado\":\"invalido\",\"comentarios\":\"Teste\",\"nota\":8}",
            "{\"emailAvaliado\":\"\",\"comentarios\":\"Teste\",\"nota\":8}",
            "{\"emailAvaliado\":\"a@empresa.com\",\"comentarios\":\"  \",\"nota\":8}",
            "{\"emailAvaliado\":\"a@empresa.com\",\"comentarios\":\"Teste\",\"nota\":-1}",
            "{\"emailAvaliado\":\"a@empresa.com\",\"comentarios\":\"Teste\",\"nota\":11}",
            "{\"emailAvaliado\":\"a@empresa.com\",\"comentarios\":\"Teste\",\"nota\":8.5}",
            "{\"emailAvaliado\":\"a@empresa.com\",\"comentarios\":\"Teste\"}",
            "{}"
    })
    void rejeitaDadosInvalidos(String json) throws Exception {
        mvc.perform(post("/avaliacoes").header("Authorization", token(claims("ADMIN")))
                        .contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
        assertThat(repository.count()).isZero();
    }

    @Test
    void corsPermiteSomenteFrontLocal() throws Exception {
        mvc.perform(options("/avaliacoes").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/avaliacoes").header("Origin", "https://outro.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private static JWTClaimsSet.Builder claims(String papel) {
        return new JWTClaimsSet.Builder()
                .issuer("https://teste.auth0.com/")
                .subject("auth0|teste")
                .audience("https://templatepf-api")
                .expirationTime(Date.from(Instant.now().plusSeconds(300)))
                .claim("https://templatepf.local/roles", List.of(papel))
                .claim("https://templatepf.local/email", "admin@empresa.com");
    }

    private static String token(JWTClaimsSet.Builder claims) throws JOSEException {
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("teste").build(), claims.build());
        jwt.sign(new RSASSASigner(chave));
        return "Bearer " + jwt.serialize();
    }

    private static String dados(int nota) {
        return """
                {"emailAvaliado":"pessoa@empresa.com","comentarios":"Boa comunicação.","nota":%d}
                """.formatted(nota);
    }
}
