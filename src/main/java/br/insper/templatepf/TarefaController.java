package br.insper.templatepf;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/evento")
public class TarefaController {
    private final TarefaRepository repository;

    public TarefaController(TarefaRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Tarefa> listar() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Tarefa cadastrar(@Valid @RequestBody NovoEvento dados, @AuthenticationPrincipal Jwt jwt) {
        return repository.save(new Tarefa(dados.titulo().strip(), dados.descricao().strip(),
                dados.data().toString(), dados.local().strip(), jwt.getClaimAsString(SecurityConfig.CLAIM_EMAIL)));
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@RequestParam("id") @Positive long id) {
        if (repository.remover(id) == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Evento não encontrado.");
        }
    }
    
    // Não criei um service para reduzir abstrações, já que nesse caso não tinha tantas regras de negócio
    public record NovoEvento(
            @NotBlank @Size(max = 120) String titulo,
            @NotBlank @Size(max = 2000) String descricao,
            @NotNull LocalDate data,
            @NotBlank @Size(max = 2000) String local) {
    }
}
