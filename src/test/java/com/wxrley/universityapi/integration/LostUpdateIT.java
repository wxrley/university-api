package com.wxrley.universityapi.integration;

import com.wxrley.universityapi.dto.request.UniversityRequestDTO;
import com.wxrley.universityapi.dto.response.UniversityResponseDTO;
import com.wxrley.universityapi.dto.response.Versioned;
import com.wxrley.universityapi.enums.UniversityType;
import com.wxrley.universityapi.exception.PreconditionFailedException;
import com.wxrley.universityapi.repository.UniversityRepository;
import com.wxrley.universityapi.service.UniversityService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Reproduz o lost update de ponta a ponta contra o PostgreSQL real, no cenário que motivou o
 * {@code If-Match}: dois clientes leem a mesma universidade, o primeiro salva, e o segundo tenta salvar
 * sobre a versão que ele leu — minutos antes, não milissegundos.
 *
 * É a prova da premissa, e ela precisa deste nível: nos {@code *ServiceTest} o repositório é mockado, então
 * a versão é a que o teste escreveu na entidade; aqui cada leitura vai ao banco, o {@code @Version} é
 * incrementado pelo Hibernate e a versão que o segundo cliente carrega é genuinamente a antiga. O caso
 * complementar, com o entity tag em dia, mostra que a mesma escrita passa — sem ele o teste ficaria
 * satisfeito com um serviço que recusasse tudo.
 *
 * Sem {@code @Transactional}, ao contrário das demais {@code *IT}: cada chamada de serviço precisa commitar
 * para a seguinte enxergar a versão nova, como acontece entre duas requisições HTTP. Por isso limpa o que
 * grava.
 */
class LostUpdateIT extends AbstractPostgresIT {

    private static final String ACRONYM = "LUP";

    @Autowired
    private UniversityService universityService;

    @Autowired
    private UniversityRepository universityRepository;

    @AfterEach
    void cleanUp() {
        universityRepository.deleteAll(
                universityRepository.findAll().stream()
                        .filter(university -> ACRONYM.equals(university.getAcronym()))
                        .toList());
    }

    @Test
    void secondWriter_ShouldBeRejected_WhenSavingOverAVersionThatSomeoneElseAlreadyChanged() {
        UUID id = createUniversity();

        // Os dois abrem a tela de edição e leem a mesma versão.
        String etagReadByBoth = universityService.findById(id).etag();

        // O primeiro salva. A versão no banco avança, e o entity tag que o segundo tem na mão envelhece.
        universityService.update(id, requestWithName("Saved by the first writer"), etagReadByBoth);

        // O segundo salva sobre o que leu — e é recusado, em vez de apagar a alteração do primeiro.
        assertThrows(PreconditionFailedException.class,
                () -> universityService.update(id, requestWithName("Saved by the second writer"), etagReadByBoth));

        assertEquals("Saved by the first writer", universityService.findById(id).body().getName());
    }

    @Test
    void secondWriter_ShouldSucceed_AfterRereadingTheResource() {
        UUID id = createUniversity();

        universityService.update(id, requestWithName("Saved by the first writer"),
                universityService.findById(id).etag());

        // Recarregar é o que a mensagem do 412 manda fazer: com o entity tag novo, a escrita passa.
        Versioned<UniversityResponseDTO> reread = universityService.findById(id);
        universityService.update(id, requestWithName("Saved by the second writer"), reread.etag());

        assertEquals("Saved by the second writer", universityService.findById(id).body().getName());
    }

    private UUID createUniversity() {
        return universityService.create(requestWithName("Lost Update University")).body().getId();
    }

    private UniversityRequestDTO requestWithName(String name) {
        UniversityRequestDTO dto = new UniversityRequestDTO();
        dto.setName(name);
        dto.setAcronym(ACRONYM);
        dto.setUniversityType("PUBLIC");
        return dto;
    }
}
