package br.com.luizrianelli.orcamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

import jakarta.validation.Validator;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Transacoes {
    public enum Tipo { RECEITA, DESPESA }

    public record Nova(
            @NotNull Tipo tipo,
            @NotBlank @Size(max = 120) String descricao,
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal valor,
            @NotNull LocalDate data) {}

    public record Registro(long id, Tipo tipo, String descricao, BigDecimal valor, LocalDate data) {}
    public record Resumo(YearMonth mes, BigDecimal receitas, BigDecimal despesas, BigDecimal saldo) {}

    private final JdbcClient banco;
    private final Validator validator;

    public Transacoes(JdbcClient banco, Validator validator) {
        this.banco = banco;
        this.validator = validator;
    }

    public Registro criar(Nova nova) {
        if (!validator.validate(nova).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe tipo, descrição, data e valor positivo com até duas casas decimais.");
        }
        String descricao = nova.descricao().strip();
        BigDecimal valor = nova.valor().setScale(2);
        var chave = new GeneratedKeyHolder();
        banco.sql("INSERT INTO transacao (tipo, descricao, valor, data) VALUES (?, ?, ?, ?)")
                .params(nova.tipo().name(), descricao, valor, nova.data())
                .update(chave, "id");
        return new Registro(Objects.requireNonNull(chave.getKey()).longValue(), nova.tipo(),
                descricao, valor, nova.data());
    }

    public List<Registro> listar(YearMonth mes) {
        return banco.sql("""
                SELECT id, tipo, descricao, valor, data
                FROM transacao WHERE data >= ? AND data < ? ORDER BY data, id
                """)
                .params(mes.atDay(1), mes.plusMonths(1).atDay(1))
                .query((linha, indice) -> new Registro(linha.getLong("id"),
                        Tipo.valueOf(linha.getString("tipo")), linha.getString("descricao"),
                        linha.getBigDecimal("valor"), linha.getObject("data", LocalDate.class)))
                .list();
    }

    public Resumo resumir(YearMonth mes) {
        return banco.sql("""
                SELECT COALESCE(SUM(CASE WHEN tipo = 'RECEITA' THEN valor END), 0) AS receitas,
                       COALESCE(SUM(CASE WHEN tipo = 'DESPESA' THEN valor END), 0) AS despesas
                FROM transacao WHERE data >= ? AND data < ?
                """)
                .params(mes.atDay(1), mes.plusMonths(1).atDay(1))
                .query((linha, indice) -> {
                    BigDecimal receitas = linha.getBigDecimal("receitas").setScale(2);
                    BigDecimal despesas = linha.getBigDecimal("despesas").setScale(2);
                    return new Resumo(mes, receitas, despesas, receitas.subtract(despesas));
                })
                .single();
    }
}
