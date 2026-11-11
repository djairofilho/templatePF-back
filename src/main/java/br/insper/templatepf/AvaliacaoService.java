package br.insper.templatepf;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AvaliacaoService {
    private final AvaliacaoRepository repository;

    public AvaliacaoService(AvaliacaoRepository repository) {
        this.repository = repository;
    }

    public List<Avaliacao> listar() {
        return repository.findAll(Sort.by(Sort.Direction.DESC, "dataAvaliacao", "id"));
    }

    public Avaliacao cadastrar(Avaliacao dados, String emailAvaliador) {
        if (emailAvaliador == null || emailAvaliador.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "O token não contém o e-mail do avaliador. Confira a Action do Auth0.");
        }
        return repository.save(new Avaliacao(emailAvaliador, dados.getEmailAvaliado(),
                dados.getComentarios(), dados.getNota()));
    }
}
