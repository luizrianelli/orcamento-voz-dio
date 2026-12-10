package br.com.luizrianelli.orcamento;

import java.time.YearMonth;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/transacoes")
public class TransacoesController {
    private final Transacoes transacoes;

    public TransacoesController(Transacoes transacoes) {
        this.transacoes = transacoes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Transacoes.Registro criar(@RequestBody Transacoes.Nova nova) {
        return transacoes.criar(nova);
    }

    @GetMapping
    public List<Transacoes.Registro> listar(
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth mes) {
        return transacoes.listar(mes);
    }

    @GetMapping("/resumo")
    public Transacoes.Resumo resumir(
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth mes) {
        return transacoes.resumir(mes);
    }
}
