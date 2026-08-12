package com.wxrley.universityapi.integration;

import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.model.University;
import com.wxrley.universityapi.repository.UniversityRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Prova que a violação de unicidade vira {@code DataIntegrityViolationException} — e portanto 409 — também
 * quando ela só alcança o banco no COMMIT, que é o instante em que ela acontece em produção.
 *
 * A distinção importa porque o caminho de tradução é outro. Num service, {@code save()} apenas faz
 * {@code persist()}: o id é um UUID gerado em memória, nada obriga um INSERT imediato e nada consulta
 * depois, então o INSERT só sai quando a transação do service commita — já fora do método. Quem traduz a
 * exceção ali é o gerenciador de transação, não o proxy do repositório. O {@code DatabaseBehaviorIT}
 * provoca todas as suas violações com {@code saveAndFlush} dentro da transação, então cobre o outro
 * caminho; sem este caso, o backstop de race condition que 11 validações de unicidade documentam nunca é
 * verificado no momento em que ele de fato ocorre.
 *
 * Diferente das demais {@code *IT}, esta classe NÃO é {@code @Transactional} — com rollback não haveria
 * commit, e o caso deixaria de existir. Por isso ela limpa o que grava.
 */
class CommitTimeConstraintIT extends AbstractPostgresIT {

    private static final String DUPLICATE_ACRONYM = "DUP";

    @Autowired
    private UniversityRepository universityRepository;

    @AfterEach
    void cleanUp() {
        universityRepository.deleteAll(
                universityRepository.findAll().stream()
                        .filter(university -> DUPLICATE_ACRONYM.equals(university.getAcronym()))
                        .toList());
    }

    @Test
    void duplicateAcronym_ShouldThrowDataIntegrityViolation_WhenTheInsertReachesTheDatabaseOnlyAtCommit() {
        universityRepository.save(newUniversity());

        // Sem flush explícito: o segundo INSERT só encosta no banco no commit da transação do próprio save.
        assertThrows(DataIntegrityViolationException.class,
                () -> universityRepository.save(newUniversity()));
    }

    private University newUniversity() {
        University university = new University();
        university.setName("Duplicate Acronym University");
        university.setAcronym(DUPLICATE_ACRONYM);
        university.setUniversityType(UniversityType.PUBLIC);
        return university;
    }
}
