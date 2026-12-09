package br.insper.templatepf;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface TarefaRepository extends JpaRepository<Tarefa, Long> {
    @Transactional
    @Modifying
    @Query("delete from Tarefa where id = :id")
    int remover(@Param("id") long id);
}
