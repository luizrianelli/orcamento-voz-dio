package br.com.luizrianelli.orcamento;

import java.time.YearMonth;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.web.server.ResponseStatusException;

public class FerramentasOrcamento {
    public record Resultado(String status, Transacoes.Registro transacao) {}

    private final Transacoes transacoes;
    private Resultado criacao;

    public FerramentasOrcamento(Transacoes transacoes) {
        this.transacoes = transacoes;
    }

    @Tool(description = "Registra uma única receita ou despesa quando solicitado. Use reais e data ISO yyyy-MM-dd.")
    public synchronized Resultado registrarTransacao(
            @ToolParam(description = "Tipo RECEITA ou DESPESA, descrição, valor em BRL e data ISO") Transacoes.Nova dados) {
        if (criacao != null) {
            return criacao;
        }
        if (dados != null) {
            try {
                criacao = new Resultado("Transação registrada.", transacoes.criar(dados));
                return criacao;
            } catch (ResponseStatusException erro) {
                return new Resultado(erro.getReason(), null);
            }
        }
        return new Resultado("Informe os dados da transação.", null);
    }

    @Tool(description = "Consulta receitas, despesas e saldo do mês em reais.")
    public Transacoes.Resumo consultarResumo(@ToolParam(description = "Mês no formato yyyy-MM") String mes) {
        return transacoes.resumir(YearMonth.parse(mes));
    }

    Resultado criacao() {
        return criacao;
    }
}
