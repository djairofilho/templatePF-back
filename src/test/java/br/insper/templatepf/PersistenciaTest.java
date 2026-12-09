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
                "--spring.datasource.url=jdbc:h2:file:" + pasta.resolve("tarefas").toString().replace('\\', '/'),
                "--spring.datasource.username=sa",
                "--spring.datasource.password=",
                "--logging.level.root=WARN",
                "--debug=false"
        };

        try (var app = new SpringApplicationBuilder(TemplatePfApplication.class).run(args)) {
            app.getBean(TarefaRepository.class).save(
                    new Tarefa("Revisar entrega", "Conferir testes", Tarefa.Prioridade.MEDIA, "criador@exemplo.com"));
        }

        try (var app = new SpringApplicationBuilder(TemplatePfApplication.class).run(args)) {
            var tarefas = app.getBean(TarefaRepository.class).findAll();
            assertThat(tarefas).hasSize(1);
            assertThat(tarefas.getFirst().getTitulo()).isEqualTo("Revisar entrega");
            assertThat(tarefas.getFirst().getPrioridade()).isEqualTo(Tarefa.Prioridade.MEDIA);
        }
    }
}
