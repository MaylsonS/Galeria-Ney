package com.pessoal.galeria_ney.infra.exception;

import lombok.Getter;

@Getter
public class RecursoNaoEncontradoException extends RuntimeException {
    private final String campo;

    public RecursoNaoEncontradoException(String campo, String mensagem) {
        super(mensagem);
        this.campo = campo;
    }
}
