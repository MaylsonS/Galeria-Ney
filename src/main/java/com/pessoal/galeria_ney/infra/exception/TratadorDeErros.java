package com.pessoal.galeria_ney.infra.exception;


import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class TratadorDeErros {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<List<DadosErroValidacao>> tratarErro400(MethodArgumentNotValidException ex) {
        var erros = ex.getFieldErrors();

        return ResponseEntity.badRequest().body(erros.stream()
                .map(DadosErroValidacao::new)
                .toList());
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    public ResponseEntity<List<DadosErroValidacao>> tratarErroRegraDeNegocio(RegraDeNegocioException ex) {
        var erro = new DadosErroValidacao(ex.getCampo(), ex.getMessage());
        return ResponseEntity.badRequest().body(List.of(erro));
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ResponseEntity<List<DadosErroValidacao>> tratarErro404(RecursoNaoEncontradoException ex) {
        var erro = new DadosErroValidacao(ex.getCampo(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(List.of(erro));
    }

    // Corrida entre duas requisições iguais (ex.: dois cliques simultâneos em "curtir"): barrado pela chave do banco.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<List<DadosErroValidacao>> tratarConflito(DataIntegrityViolationException ex) {
        var erro = new DadosErroValidacao("requisicao", "Operação conflita com um registro já existente.");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(List.of(erro));
    }

    public record DadosErroValidacao(String campo, String mensagem) {
        public DadosErroValidacao(FieldError erro) {
            this(erro.getField(), erro.getDefaultMessage());
        }
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<List<DadosErroValidacao>> tratarErroParametroAusente(MissingServletRequestParameterException ex) {
        var erro = new DadosErroValidacao(ex.getParameterName(), "Este campo é obrigatório no envio do formulário.");
        return ResponseEntity.badRequest().body(List.of(erro));
    }



}
