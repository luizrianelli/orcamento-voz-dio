package br.com.luizrianelli.orcamento;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiAudioSpeechModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("!local")
@RequestMapping("/api/assistente")
public class AssistenteController {
    public record Mensagem(@NotBlank @Size(max = 2000) String texto) {}
    public record Resposta(String comando, String resposta, Transacoes.Registro transacao) {}

    private static final Set<String> EXTENSOES = Set.of("mp3", "wav", "m4a", "webm", "mp4", "ogg", "flac");
    private final ChatClient chat;
    private final OpenAiAudioTranscriptionModel transcricao;
    private final OpenAiAudioSpeechModel voz;
    private final Transacoes transacoes;

    public AssistenteController(ChatClient.Builder chat, OpenAiAudioTranscriptionModel transcricao,
            OpenAiAudioSpeechModel voz, Transacoes transacoes) {
        this.chat = chat.build();
        this.transcricao = transcricao;
        this.voz = voz;
        this.transacoes = transacoes;
    }

    @PostMapping("/texto")
    public Resposta texto(@Valid @RequestBody Mensagem mensagem) {
        return responder(mensagem.texto());
    }

    @PostMapping(value = "/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Resposta audio(@RequestPart("arquivo") MultipartFile arquivo) {
        String nome = arquivo.getOriginalFilename();
        int ponto = nome == null ? -1 : nome.lastIndexOf('.');
        if (arquivo.isEmpty() || ponto < 0 || !EXTENSOES.contains(nome.substring(ponto + 1).toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie um arquivo de áudio válido.");
        }
        String comando = transcricao.transcribe(arquivo.getResource());
        if (comando == null || comando.isBlank() || comando.length() > 2000) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Envie um comando audível com até 2000 caracteres após a transcrição.");
        }
        return responder(comando);
    }

    @PostMapping(value = "/voz", produces = "audio/mpeg")
    public byte[] voz(@Valid @RequestBody Mensagem mensagem) {
        return voz.call(mensagem.texto());
    }

    private Resposta responder(String comando) {
        var ferramentas = new FerramentasOrcamento(transacoes);
        String resposta;
        try {
            resposta = chat.prompt()
                    .system("""
                            Você é um assistente de orçamento em português brasileiro.
                            Hoje é %s no fuso de São Paulo. A moeda é BRL.
                            Registre uma única transação somente se o usuário solicitar claramente.
                            Se faltarem valor, tipo ou descrição, peça os dados. Sem data explícita, use hoje.
                            Para consultas mensais use consultarResumo; sem mês informado, use o mês atual.
                            Use os resultados das ferramentas. Nunca invente saldos nem confirme uma gravação sem resultado.
                            Peça comandos separados quando houver múltiplos lançamentos.
                            """.formatted(LocalDate.now(ZoneId.of("America/Sao_Paulo"))))
                    .user(comando)
                    .tools(ferramentas)
                    .call()
                    .content();
        } catch (RuntimeException erro) {
            if (ferramentas.criacao() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Falha ao processar o comando.", erro);
            }
            resposta = null;
        }
        var criacao = ferramentas.criacao();
        if (criacao != null) {
            return new Resposta(comando, "Transação registrada com ID " + criacao.transacao().id() + ".",
                    criacao.transacao());
        }
        if (resposta == null || resposta.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O assistente retornou uma resposta vazia.");
        }
        return new Resposta(comando, resposta, null);
    }
}
