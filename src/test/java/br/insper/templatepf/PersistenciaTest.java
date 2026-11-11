package br.insper.templatepf;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenciaTest {
    @TempDir
    Path pasta;

    @Test
    void dadosContinuamAposReiniciarAplicacao() {
        String[] args = {
                "--server.port=0",
                "--spring.datasource.url=jdbc:h2:file:" + pasta.resolve("avaliacoes").toString().replace('\\', '/'),
                "--logging.level.root=WARN",
                "--debug=false"
        };

        try (var app = new SpringApplicationBuilder(TemplatePfApplication.class).run(args)) {
            app.getBean(AvaliacaoRepository.class).save(
                    new Avaliacao("admin@empresa.com", new NovaAvaliacao("pessoa@empresa.com", "Persistência", 10)));
        }

        try (var app = new SpringApplicationBuilder(TemplatePfApplication.class).run(args)) {
            var avaliacoes = app.getBean(AvaliacaoRepository.class).findAll();
            assertThat(avaliacoes).hasSize(1);
            assertThat(avaliacoes.getFirst().getComentarios()).isEqualTo("Persistência");
            assertThat(avaliacoes.getFirst().getNota()).isEqualTo(10);
        }
    }
}
