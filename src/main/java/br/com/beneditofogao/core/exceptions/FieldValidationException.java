package br.com.beneditofogao.core.exceptions;

public class FieldValidationException extends BaseException {

    private static final long serialVersionUID = 1L;

    private final String field;

    public FieldValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() { return field; }
}
