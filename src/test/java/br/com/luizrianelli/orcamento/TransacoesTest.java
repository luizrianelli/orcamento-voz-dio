package br.com.luizrianelli.orcamento;

import java.time.YearMonth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:orcamento-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@ActiveProfiles("local")
class TransacoesTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcClient banco;

    @BeforeEach
    void limparBanco() {
        banco.sql("DELETE FROM transacao").update();
    }

    @Test
    void calculaResumoApenasDoMesSolicitado() throws Exception {
        cadastrar("RECEITA", "500.00", "2026-12-01");
        cadastrar("DESPESA", "75.50", "2026-12-31");
        cadastrar("DESPESA", "10.00", "2027-01-01");

        mvc.perform(get("/api/transacoes/resumo").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receitas").value(500.00))
                .andExpect(jsonPath("$.despesas").value(75.50))
                .andExpect(jsonPath("$.saldo").value(424.50));

        mvc.perform(get("/api/transacoes").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void rejeitaValorNegativoEDevolveSaldoZero() throws Exception {
        mvc.perform(post("/api/transacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(json("DESPESA", "-1.00", "2026-12-01")))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/transacoes/resumo").param("mes", YearMonth.of(2026, 12).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.saldo").value(0.00));
    }

    private void cadastrar(String tipo, String valor, String data) throws Exception {
        mvc.perform(post("/api/transacoes").contentType(MediaType.APPLICATION_JSON)
                        .content(json(tipo, valor, data)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());
    }

    private String json(String tipo, String valor, String data) {
        return """
                {"tipo":"%s","descricao":"Exemplo","valor":%s,"data":"%s"}
                """.formatted(tipo, valor, data);
    }
}
